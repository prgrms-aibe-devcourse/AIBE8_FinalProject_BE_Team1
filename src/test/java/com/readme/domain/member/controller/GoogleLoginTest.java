package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readme.domain.member.entity.Member;
import com.readme.domain.member.entity.SignInMethod;
import com.readme.domain.member.mapper.MemberMapper;
import com.readme.domain.member.repository.MemberRepository;
import com.readme.global.security.OAuth2SuccessHandler;
import jakarta.servlet.http.Cookie;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// 실제 구글은 테스트에서 부를 수 없으므로, 구글에서 돌아온 사용자 정보를 꾸며서 성공 핸들러에 직접 넣는다
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GoogleLoginTest {

    private static final String GOOGLE_ID = "google-test-id";
    private static final String EMAIL = "google@readme.com";
    private static final String CALLBACK_URL = "http://localhost:5173/oauth2/callback";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OAuth2SuccessHandler oAuth2SuccessHandler;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberMapper memberMapper;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private final List<String> refreshTokens = new ArrayList<>();

    @AfterEach
    void deleteRefreshTokens() {
        refreshTokens.forEach(token -> redisTemplate.delete("refresh_token:" + token));
        memberRepository
                .findByGoogleId(GOOGLE_ID)
                .ifPresent(member -> redisTemplate.delete("member_refresh_tokens:" + member.getId()));
    }

    @Test
    void 처음_온_구글_계정은_가입되고_쿠키를_받아_프론트로_간다() throws Exception {
        MockHttpServletResponse response = googleLogin(GOOGLE_ID, EMAIL);

        assertThat(response.getRedirectedUrl()).isEqualTo(CALLBACK_URL);
        assertThat(refreshTokenCookie(response)).isNotNull();
        Member member = memberRepository.findByGoogleId(GOOGLE_ID).orElseThrow();
        assertThat(member.getEmail()).isEqualTo(EMAIL);
        assertThat(member.getPassword()).isNull();
    }

    @Test
    void 구글_회원은_내_정보의_가입_방식이_GOOGLE이다() throws Exception {
        googleLogin(GOOGLE_ID, EMAIL);

        // 내 정보 응답(GET /api/members/me 등)은 모두 이 변환을 거친다
        assertThat(memberMapper.toResponse(member()).signInMethod()).isEqualTo(SignInMethod.GOOGLE);
    }

    @Test
    void 같은_구글_계정이_다시_오면_새로_가입하지_않는다() throws Exception {
        googleLogin(GOOGLE_ID, EMAIL);
        long memberCount = memberRepository.count();

        MockHttpServletResponse response = googleLogin(GOOGLE_ID, EMAIL);

        assertThat(response.getRedirectedUrl()).isEqualTo(CALLBACK_URL);
        assertThat(memberRepository.count()).isEqualTo(memberCount);
    }

    @Test
    void 이메일로_가입한_주소면_막고_에러_코드를_붙여_프론트로_보낸다() throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "password1!", "nickname": "이메일회원"}
                                """.formatted(EMAIL)))
                .andExpect(status().isCreated());

        MockHttpServletResponse response = googleLogin(GOOGLE_ID, EMAIL.toUpperCase());

        assertThat(response.getRedirectedUrl())
                .isEqualTo(CALLBACK_URL + "?error=GOOGLE_EMAIL_ALREADY_REGISTERED_EXCEPTION");
        assertThat(refreshTokenCookie(response)).isNull();
        assertThat(memberRepository.findByGoogleId(GOOGLE_ID)).isEmpty();
    }

    @Test
    void 탈퇴_2주_안이면_다시_로그인할_때_복구된다() throws Exception {
        googleLogin(GOOGLE_ID, EMAIL);
        member().withdraw(LocalDateTime.now().minusDays(13));

        MockHttpServletResponse response = googleLogin(GOOGLE_ID, EMAIL);

        assertThat(response.getRedirectedUrl()).isEqualTo(CALLBACK_URL);
        assertThat(refreshTokenCookie(response)).isNotNull();
        assertThat(member().isDeleted()).isFalse();
    }

    @Test
    void 탈퇴_2주가_지났으면_막고_에러_코드를_붙여_프론트로_보낸다() throws Exception {
        googleLogin(GOOGLE_ID, EMAIL);
        member().withdraw(LocalDateTime.now().minusDays(15));

        MockHttpServletResponse response = googleLogin(GOOGLE_ID, EMAIL);

        assertThat(response.getRedirectedUrl()).isEqualTo(CALLBACK_URL + "?error=GOOGLE_LOGIN_FAILED_EXCEPTION");
        assertThat(refreshTokenCookie(response)).isNull();
        assertThat(member().isDeleted()).isTrue();
    }

    @Test
    void 구글_로그인_시작_주소는_구글_로그인_페이지로_보낸다() throws Exception {
        String location = mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().isFound())
                .andReturn()
                .getResponse()
                .getHeader(HttpHeaders.LOCATION);

        assertThat(location).startsWith("https://accounts.google.com/o/oauth2/v2/auth");
    }

    @Test
    void 구글에서_실패하고_돌아오면_에러_코드를_붙여_프론트로_보낸다() throws Exception {
        // 시작 요청 없이 돌아온 것처럼 부르면 로그인 요청을 찾지 못해 실패한다 (동의 화면 [취소]와 같은 길)
        mockMvc.perform(get("/login/oauth2/code/google").param("code", "test").param("state", "test"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(CALLBACK_URL + "?error=GOOGLE_LOGIN_FAILED_EXCEPTION"));
    }

    private MockHttpServletResponse googleLogin(String googleId, String email) throws Exception {
        OAuth2User googleUser = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("OAUTH2_USER")), Map.of("sub", googleId, "email", email), "sub");
        OAuth2AuthenticationToken authentication =
                new OAuth2AuthenticationToken(googleUser, googleUser.getAuthorities(), "google");
        MockHttpServletResponse response = new MockHttpServletResponse();
        oAuth2SuccessHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication);

        Cookie cookie = refreshTokenCookie(response);
        if (cookie != null) {
            refreshTokens.add(cookie.getValue());
        }
        return response;
    }

    private Cookie refreshTokenCookie(MockHttpServletResponse response) {
        return response.getCookie("refreshToken");
    }

    private Member member() {
        return memberRepository.findByGoogleId(GOOGLE_ID).orElseThrow();
    }
}
