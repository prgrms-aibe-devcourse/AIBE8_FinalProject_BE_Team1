package com.readme.global.security;

import com.readme.domain.member.dto.LoginResult;
import com.readme.domain.member.service.AuthService;
import com.readme.global.exception.BusinessException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        OAuth2User googleUser = (OAuth2User) authentication.getPrincipal();
        String googleId = googleUser.getAttribute("sub");
        String email = googleUser.getAttribute("email");
        Boolean emailVerified = googleUser.getAttribute("email_verified");

        log.info("googleId: {}, email: {}, emailVerified: {}", googleId, email, emailVerified);

        // 쿠키를 심고 프론트로 보내는 일은 다음 단계에서 붙인다. 지금은 로그로 결과만 확인한다
        try {
            LoginResult result = authService.googleLogin(googleId, email);
            log.info("구글 로그인 성공: refreshToken 발급됨={}", result.refreshToken() != null);
        } catch (BusinessException e) {
            log.warn("구글 로그인 막힘: {}", e.getErrorCode());
        }
    }
}
