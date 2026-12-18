package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.readme.domain.member.entity.Member;
import com.readme.domain.member.repository.MemberRepository;
import com.readme.domain.member.service.MemberService;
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
import org.springframework.http.HttpHeaders;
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
class WithdrawTest {

    private static final String EMAIL = "withdraw@readme.com";
    private static final String PASSWORD = "password1!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberService memberService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<String> refreshTokens = new ArrayList<>();
    private Long memberId;

    @BeforeEach
    void signup() throws Exception {
        signup(EMAIL).andExpect(status().isCreated());
        memberId = memberRepository.findByEmail(EMAIL).orElseThrow().getId();
    }

    @AfterEach
    void deleteRefreshTokens() {
        refreshTokens.forEach(token -> redisTemplate.delete("refresh_token:" + token));
        redisTemplate.delete("member_refresh_tokens:" + memberId);
    }

    @Test
    void 탈퇴하면_204와_만료된_쿠키를_주고_모든_기기의_Refresh_Token을_지운다() throws Exception {
        String accessToken = login();
        login();

        MvcResult result = withdraw(accessToken, PASSWORD)
                .andExpect(status().isNoContent())
                .andReturn();

        assertThat(result.getResponse().getCookie("refreshToken").getMaxAge()).isZero();
        assertThat(memberRepository.findByEmail(EMAIL).orElseThrow().isDeleted())
                .isTrue();
        refreshTokens.forEach(token ->
                assertThat(redisTemplate.hasKey("refresh_token:" + token)).isFalse());
        assertThat(redisTemplate.hasKey("member_refresh_tokens:" + memberId)).isFalse();
        mockMvc.perform(post("/api/public/auth/reissue").cookie(new Cookie("refreshToken", refreshTokens.get(0))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 비밀번호가_틀리면_401이고_탈퇴되지_않는다() throws Exception {
        String accessToken = login();

        withdraw(accessToken, "wrong-password1!")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH_EXCEPTION"));
        assertThat(memberRepository.findByEmail(EMAIL).orElseThrow().isDeleted())
                .isFalse();
    }

    @Test
    void 이메일_가입_회원이_비밀번호_없이_요청하면_401이고_탈퇴되지_않는다() throws Exception {
        String accessToken = login();

        withdrawWithoutBody(accessToken)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH_EXCEPTION"));
        assertThat(memberRepository.findByEmail(EMAIL).orElseThrow().isDeleted())
                .isFalse();
    }

    @Test
    void 구글로만_가입한_회원은_본문_없이_탈퇴할_수_있다() throws Exception {
        String accessToken = login();
        Member member = memberRepository.findById(memberId).orElseThrow();
        ReflectionTestUtils.setField(member, "password", null);

        withdrawWithoutBody(accessToken).andExpect(status().isNoContent());
        assertThat(member.isDeleted()).isTrue();
    }

    @Test
    void 비밀번호를_5번_틀리면_잠기고_로그인도_막힌다() throws Exception {
        String accessToken = login();
        for (int i = 0; i < 4; i++) {
            withdraw(accessToken, "wrong-password1!").andExpect(status().isUnauthorized());
        }

        withdraw(accessToken, "wrong-password1!")
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED_EXCEPTION"));
        withdraw(accessToken, PASSWORD).andExpect(status().isLocked());
        assertThat(memberRepository.findByEmail(EMAIL).orElseThrow().isDeleted())
                .isFalse();
        mockMvc.perform(post("/api/public/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isLocked());
    }

    @Test
    void 탈퇴하고_2주_안에_같은_이메일로_가입하면_409이고_중복_확인은_false() throws Exception {
        withdraw(login(), PASSWORD).andExpect(status().isNoContent());

        signup(EMAIL)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WITHDRAWN_EMAIL_EXCEPTION"));
        mockMvc.perform(get("/api/public/auth/check-email").param("email", EMAIL))
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void 탈퇴한_지_2주가_지나면_개인정보를_비우고_같은_이메일로_다시_가입할_수_있다() throws Exception {
        withdraw(login(), PASSWORD).andExpect(status().isNoContent());
        Member member = memberRepository.findById(memberId).orElseThrow();
        ReflectionTestUtils.setField(member, "deletedAt", LocalDateTime.now().minusDays(15));

        int cleared = memberService.clearWithdrawnMembers(LocalDateTime.now());

        assertThat(cleared).isEqualTo(1);
        assertThat(member.getEmail()).isNull();
        assertThat(member.getNickname()).isNull();
        assertThat(member.getPassword()).isNull();
        memberRepository.flush();
        signup(EMAIL).andExpect(status().isCreated());
    }

    @Test
    void 탈퇴한_지_2주가_안_됐으면_비우지_않는다() throws Exception {
        withdraw(login(), PASSWORD).andExpect(status().isNoContent());

        assertThat(memberService.clearWithdrawnMembers(LocalDateTime.now())).isZero();
    }

    private ResultActions withdraw(String accessToken, String password) throws Exception {
        return mockMvc.perform(delete("/api/members/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"password": "%s"}
                        """.formatted(password)));
    }

    private ResultActions withdrawWithoutBody(String accessToken) throws Exception {
        return mockMvc.perform(delete("/api/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private ResultActions signup(String email) throws Exception {
        return mockMvc.perform(post("/api/public/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "nickname": "탈퇴"}
                        """.formatted(email, PASSWORD)));
    }

    private String login() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/public/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        refreshTokens.add(result.getResponse().getCookie("refreshToken").getValue());
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }
}
