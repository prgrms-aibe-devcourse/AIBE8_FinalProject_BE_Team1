package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readme.domain.member.entity.Member;
import com.readme.domain.member.repository.MemberRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoginLockTest {

    private static final String EMAIL = "lock@readme.com";
    private static final String PASSWORD = "password1!";
    private static final String WRONG = "wrong-password1!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<String> savedRefreshTokens = new ArrayList<>();

    @BeforeEach
    void signup() throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "nickname": "잠금"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isCreated());
    }

    @AfterEach
    void deleteRefreshTokens() {
        savedRefreshTokens.forEach(token -> redisTemplate.delete("refresh_token:" + token));
    }

    @Test
    void 네_번까지_틀리면_401이고_다섯_번째에_10분_잠기며_423() throws Exception {
        for (int i = 0; i < 4; i++) {
            login(WRONG).andExpect(status().isUnauthorized());
        }

        login(WRONG)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED_EXCEPTION"))
                .andExpect(jsonPath("$.errors.unlockAt").exists());
        LocalDateTime lockedUntil = member().getLockedUntil();
        assertThat(lockedUntil)
                .isBetween(
                        LocalDateTime.now().plusMinutes(9), LocalDateTime.now().plusMinutes(11));
    }

    @Test
    void 잠겨_있으면_비밀번호가_맞아도_423이고_실패_횟수는_늘지_않는다() throws Exception {
        failFiveTimes();

        login(PASSWORD).andExpect(status().isLocked());
        assertThat(member().getLoginFailCount()).isEqualTo(5);
    }

    @Test
    void 잠금이_풀린_뒤_로그인에_성공하면_실패_횟수가_0이_된다() throws Exception {
        failFiveTimes();
        unlock();

        MvcResult result = login(PASSWORD).andExpect(status().isOk()).andReturn();
        savedRefreshTokens.add(result.getResponse().getCookie("refreshToken").getValue());
        assertThat(member().getLoginFailCount()).isZero();
        assertThat(member().getLockedUntil()).isNull();
    }

    @Test
    void 첫_잠금이_풀린_뒤_또_틀리면_30분_잠긴다() throws Exception {
        failFiveTimes();
        unlock();

        login(WRONG).andExpect(status().isLocked());
        assertThat(member().getLockedUntil())
                .isBetween(
                        LocalDateTime.now().plusMinutes(29), LocalDateTime.now().plusMinutes(31));
    }

    private void failFiveTimes() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(WRONG);
        }
    }

    private void unlock() {
        ReflectionTestUtils.setField(
                member(), "lockedUntil", LocalDateTime.now().minusSeconds(1));
    }

    private Member member() {
        return memberRepository.findByEmail(EMAIL).orElseThrow();
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/api/public/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(EMAIL, password)));
    }
}
