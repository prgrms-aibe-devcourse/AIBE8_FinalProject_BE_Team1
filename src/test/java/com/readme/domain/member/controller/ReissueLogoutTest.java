package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readme.domain.member.entity.Member;
import com.readme.domain.member.repository.MemberRepository;
import jakarta.servlet.http.Cookie;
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

// 회원은 테스트가 끝나면 되돌리고, Redis에 저장한 Refresh Token은 직접 지운다
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReissueLogoutTest {

    private static final String EMAIL = "reissue@readme.com";
    private static final String PASSWORD = "password1!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private MemberRepository memberRepository;

    private final List<String> savedRefreshTokens = new ArrayList<>();

    @BeforeEach
    void signup() throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "nickname": "재발급"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isCreated());
    }

    @AfterEach
    void deleteRefreshTokens() {
        savedRefreshTokens.forEach(token -> redisTemplate.delete("refresh_token:" + token));
    }

    @Test
    void 재발급하면_새_Access_Token과_새_Refresh_Token을_주고_쓴_토큰은_지운다() throws Exception {
        String oldRefreshToken = loginAndGetRefreshToken();

        MvcResult result = reissue(oldRefreshToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn();

        String newRefreshToken = saveCookie(result);
        assertThat(newRefreshToken).isNotEqualTo(oldRefreshToken);
        assertThat(redisTemplate.hasKey("refresh_token:" + oldRefreshToken)).isFalse();
        assertThat(redisTemplate.hasKey("refresh_token:" + newRefreshToken)).isTrue();
    }

    @Test
    void 한_번_쓴_Refresh_Token으로_다시_재발급하면_401() throws Exception {
        String refreshToken = loginAndGetRefreshToken();
        saveCookie(reissue(refreshToken).andExpect(status().isOk()).andReturn());

        reissue(refreshToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN_EXCEPTION"));
    }

    @Test
    void 쿠키_없이_재발급하면_401() throws Exception {
        mockMvc.perform(post("/api/public/auth/reissue"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN_EXCEPTION"));
    }

    @Test
    void 탈퇴한_회원은_재발급할_수_없다() throws Exception {
        String refreshToken = loginAndGetRefreshToken();
        Member member = memberRepository.findByEmail(EMAIL).orElseThrow();
        ReflectionTestUtils.setField(member, "deletedAt", LocalDateTime.now());

        reissue(refreshToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN_EXCEPTION"));
    }

    @Test
    void 로그아웃하면_Refresh_Token을_지우고_쿠키를_만료시킨다() throws Exception {
        String refreshToken = loginAndGetRefreshToken();

        MvcResult result = mockMvc.perform(
                        post("/api/public/auth/logout").cookie(new Cookie("refreshToken", refreshToken)))
                .andExpect(status().isNoContent())
                .andReturn();

        Cookie cookie = result.getResponse().getCookie("refreshToken");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getMaxAge()).isZero();
        assertThat(cookie.getPath()).isEqualTo("/api/public/auth");
        assertThat(redisTemplate.hasKey("refresh_token:" + refreshToken)).isFalse();
        reissue(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void 쿠키_없이_로그아웃해도_204() throws Exception {
        mockMvc.perform(post("/api/public/auth/logout")).andExpect(status().isNoContent());
    }

    private ResultActions reissue(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/public/auth/reissue").cookie(new Cookie("refreshToken", refreshToken)));
    }

    private String loginAndGetRefreshToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/public/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return saveCookie(result);
    }

    private String saveCookie(MvcResult result) {
        String refreshToken = result.getResponse().getCookie("refreshToken").getValue();
        savedRefreshTokens.add(refreshToken);
        return refreshToken;
    }
}
