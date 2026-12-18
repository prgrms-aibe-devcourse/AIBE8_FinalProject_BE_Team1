package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.readme.global.security.JwtProvider;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// 회원은 테스트가 끝나면 되돌리고, Redis에 저장한 Refresh Token은 직접 지운다
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoginTest {

    private static final String EMAIL = "login@readme.com";
    private static final String PASSWORD = "password1!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Value("${readme.jwt.secret}")
    private String jwtSecret;

    private final List<String> savedRefreshTokens = new ArrayList<>();

    @BeforeEach
    void signup() throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "nickname": "로그인"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isCreated());
    }

    @AfterEach
    void deleteRefreshTokens() {
        savedRefreshTokens.forEach(token -> redisTemplate.delete("refresh_token:" + token));
    }

    @Test
    void 로그인하면_Access_Token은_본문으로_Refresh_Token은_HttpOnly_쿠키로_준다() throws Exception {
        MvcResult result = login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn();

        Cookie cookie = result.getResponse().getCookie("refreshToken");
        assertThat(cookie).isNotNull();
        savedRefreshTokens.add(cookie.getValue());
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/api/public/auth");
        assertThat(cookie.getMaxAge()).isEqualTo((int) Duration.ofDays(14).toSeconds());
        assertThat(redisTemplate.opsForValue().get("refresh_token:" + cookie.getValue()))
                .isNotNull();
        assertThat(redisTemplate.getExpire("refresh_token:" + cookie.getValue()))
                .isBetween(
                        Duration.ofDays(14).toSeconds() - 60,
                        Duration.ofDays(14).toSeconds());
    }

    @Test
    void 비밀번호가_틀리면_401() throws Exception {
        login(EMAIL, "wrong-password1!")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED_EXCEPTION"));
    }

    @Test
    void 가입하지_않은_이메일이면_비밀번호가_틀렸을_때와_같은_401() throws Exception {
        login("nobody@readme.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED_EXCEPTION"));
    }

    @Test
    void 로그인해서_받은_토큰으로_내_정보를_조회한다() throws Exception {
        String accessToken = loginAndGetAccessToken();

        mockMvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.nickname").value("로그인"));
    }

    @Test
    void 토큰이_없으면_내_정보를_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/api/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED_EXCEPTION"));
    }

    @Test
    void 위조한_토큰이면_401() throws Exception {
        String accessToken = loginAndGetAccessToken();
        String forged = accessToken.substring(0, accessToken.length() - 2) + "xx";

        mockMvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 만료된_토큰이면_401() throws Exception {
        JwtProvider expiredTokenProvider = new JwtProvider(jwtSecret, Duration.ofSeconds(-1));
        String expired = expiredTokenProvider.createAccessToken(1L, "USER");

        mockMvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 일반_회원_토큰으로_관리자_API를_부르면_403() throws Exception {
        String accessToken = loginAndGetAccessToken();

        mockMvc.perform(get("/api/admin/anything").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isForbidden());
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/public/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    private String loginAndGetAccessToken() throws Exception {
        MvcResult result = login(EMAIL, PASSWORD).andExpect(status().isOk()).andReturn();
        savedRefreshTokens.add(result.getResponse().getCookie("refreshToken").getValue());
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
