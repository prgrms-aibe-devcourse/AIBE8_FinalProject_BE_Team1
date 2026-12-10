package com.readme.global.security;

import com.readme.global.exception.ErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Component
public class OAuth2FailureHandler implements AuthenticationFailureHandler {

    private final String redirectUri;

    public OAuth2FailureHandler(@Value("${readme.oauth2.redirect-uri}") String redirectUri) {
        this.redirectUri = redirectUri;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException, ServletException {
        String errorUri = UriComponentsBuilder.fromUriString(redirectUri)
                .queryParam("error", ErrorCode.GOOGLE_LOGIN_FAILED_EXCEPTION.name())
                .toUriString();
        response.sendRedirect(errorUri);
        log.warn("구글 로그인 막힘: {}", exception.getMessage());
    }
}
