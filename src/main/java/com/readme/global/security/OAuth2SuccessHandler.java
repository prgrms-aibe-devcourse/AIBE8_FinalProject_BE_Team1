package com.readme.global.security;

import com.readme.domain.member.dto.LoginResult;
import com.readme.domain.member.service.AuthService;
import com.readme.global.exception.BusinessException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Component
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;
    private final String redirectUri;

    public OAuth2SuccessHandler(
            AuthService authService,
            RefreshTokenCookie refreshTokenCookie,
            @Value("${readme.oauth2.redirect-uri}") String redirectUri) {
        this.authService = authService;
        this.refreshTokenCookie = refreshTokenCookie;
        this.redirectUri = redirectUri;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        OAuth2User googleUser = (OAuth2User) authentication.getPrincipal();
        String googleId = googleUser.getAttribute("sub");
        String email = googleUser.getAttribute("email");
        Boolean emailVerified = googleUser.getAttribute("email_verified");

        try {
            LoginResult result = authService.googleLogin(googleId, email);
            response.addHeader(
                    HttpHeaders.SET_COOKIE,
                    refreshTokenCookie.create(result.refreshToken()).toString());
            response.sendRedirect(redirectUri);
        } catch (BusinessException e) {
            String errorUri = UriComponentsBuilder.fromUriString(redirectUri)
                    .queryParam("error", e.getErrorCode().name())
                    .toUriString();
            response.sendRedirect(errorUri);
            log.warn("구글 로그인 막힘: {}", e.getErrorCode().name());
        }
    }
}
