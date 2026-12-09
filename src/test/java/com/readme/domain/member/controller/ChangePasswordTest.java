package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.readme.domain.member.repository.MemberRepository;
import jakarta.servlet.http.Cookie;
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
class ChangePasswordTest {

    private static final String EMAIL = "pw@readme.com";
    private static final String PASSWORD = "password1!";
    private static final String NEW_PASSWORD = "newPassword2@";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<String> refreshTokens = new ArrayList<>();

    @BeforeEach
    void signup() throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "nickname": "비번"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isCreated());
    }

    @AfterEach
    void deleteRefreshTokens() {
        refreshTokens.forEach(token -> redisTemplate.delete("refresh_token:" + token));
        redisTemplate.delete("member_refresh_tokens:"
                + memberRepository.findByEmail(EMAIL).orElseThrow().getId());
    }

    @Test
    void 바꾸면_204와_만료된_쿠키를_주고_새_비밀번호로만_로그인되며_모든_기기가_로그아웃된다() throws Exception {
        String accessToken = login(PASSWORD);
        login(PASSWORD);

        MvcResult result = change(accessToken, PASSWORD, NEW_PASSWORD)
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(result.getResponse().getCookie("refreshToken").getMaxAge()).isZero();
        for (String token : List.copyOf(refreshTokens)) {
            mockMvc.perform(post("/api/public/auth/reissue").cookie(new Cookie("refreshToken", token)))
                    .andExpect(status().isUnauthorized());
        }
        loginRequest(PASSWORD).andExpect(status().isUnauthorized());
        login(NEW_PASSWORD);
    }

    @Test
    void 현재_비밀번호가_틀리면_401() throws Exception {
        change(login(PASSWORD), "wrong-password1!", NEW_PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH_EXCEPTION"));
    }

    @Test
    void 현재_비밀번호를_5번_틀리면_잠기고_로그인도_막힌다() throws Exception {
        String accessToken = login(PASSWORD);
        for (int i = 0; i < 4; i++) {
            change(accessToken, "wrong-password1!", NEW_PASSWORD).andExpect(status().isUnauthorized());
        }

        change(accessToken, "wrong-password1!", NEW_PASSWORD)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED_EXCEPTION"));
        change(accessToken, PASSWORD, NEW_PASSWORD).andExpect(status().isLocked());
        loginRequest(PASSWORD).andExpect(status().isLocked());
    }

    @Test
    void 새_비밀번호가_규칙에_맞지_않으면_400() throws Exception {
        change(login(PASSWORD), PASSWORD, "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").exists());
    }

    @Test
    void 구글로만_가입해_비밀번호가_없으면_400() throws Exception {
        String accessToken = login(PASSWORD);
        ReflectionTestUtils.setField(memberRepository.findByEmail(EMAIL).orElseThrow(), "password", null);

        change(accessToken, PASSWORD, NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_NOT_SET_EXCEPTION"));
    }

    private ResultActions change(String accessToken, String currentPassword, String newPassword) throws Exception {
        return mockMvc.perform(patch("/api/members/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword": "%s", "newPassword": "%s"}
                        """.formatted(currentPassword, newPassword)));
    }

    private ResultActions loginRequest(String password) throws Exception {
        return mockMvc.perform(post("/api/public/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(EMAIL, password)));
    }

    private String login(String password) throws Exception {
        MvcResult result = loginRequest(password).andExpect(status().isOk()).andReturn();
        refreshTokens.add(result.getResponse().getCookie("refreshToken").getValue());
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
