package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RestoreTest {

    private static final String EMAIL = "restore@readme.com";
    private static final String PASSWORD = "password1!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<String> refreshTokens = new ArrayList<>();

    @BeforeEach
    void signupAndWithdraw() throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "nickname": "복구"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isCreated());
        MvcResult login = request("/api/public/auth/login", PASSWORD)
                .andExpect(status().isOk())
                .andReturn();
        refreshTokens.add(login.getResponse().getCookie("refreshToken").getValue());
        String accessToken = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        mockMvc.perform(delete("/api/members/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password": "%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isNoContent());
    }

    @AfterEach
    void deleteRefreshTokens() {
        refreshTokens.forEach(token -> redisTemplate.delete("refresh_token:" + token));
        redisTemplate.delete("member_refresh_tokens:" + member().getId());
    }

    @Test
    void 탈퇴한_회원이_비밀번호까지_맞게_로그인하면_403() throws Exception {
        request("/api/public/auth/login", PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEMBER_WITHDRAWN_EXCEPTION"));
    }

    @Test
    void 탈퇴한_회원이라도_비밀번호가_틀리면_401이라_탈퇴_여부를_알_수_없다() throws Exception {
        request("/api/public/auth/login", "wrong-password1!")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED_EXCEPTION"));
    }

    @Test
    void 복구하면_탈퇴가_취소되고_바로_로그인된다() throws Exception {
        MvcResult result = request("/api/public/auth/restore", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn();
        refreshTokens.add(result.getResponse().getCookie("refreshToken").getValue());

        assertThat(member().isDeleted()).isFalse();
    }

    @Test
    void 탈퇴한_지_2주가_지났으면_복구할_수_없다() throws Exception {
        ReflectionTestUtils.setField(member(), "deletedAt", LocalDateTime.now().minusDays(15));

        request("/api/public/auth/restore", PASSWORD)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESTORABLE_MEMBER_NOT_FOUND_EXCEPTION"));
        request("/api/public/auth/login", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴하지_않은_회원은_복구할_것이_없다() throws Exception {
        ReflectionTestUtils.setField(member(), "deletedAt", null);

        request("/api/public/auth/restore", PASSWORD).andExpect(status().isNotFound());
    }

    @Test
    void 복구도_비밀번호가_틀리면_401() throws Exception {
        request("/api/public/auth/restore", "wrong-password1!").andExpect(status().isUnauthorized());
    }

    private Member member() {
        return memberRepository.findByEmail(EMAIL).orElseThrow();
    }

    private ResultActions request(String url, String password) throws Exception {
        return mockMvc.perform(
                post(url).contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(EMAIL, password)));
    }
}
