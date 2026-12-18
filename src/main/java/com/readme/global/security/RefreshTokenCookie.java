package com.readme.global.security;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Refresh Token을 HttpOnly 쿠키로 만든다.
 */
@Component
public class RefreshTokenCookie {

    public static final String NAME = "refreshToken";
    // 재발급·로그아웃 요청에만 쿠키가 붙도록 경로를 좁힌다
    private static final String PATH = "/api/public/auth";

    private final Duration refreshTokenExpiration;

    public RefreshTokenCookie(@Value("${readme.jwt.refresh-token-expiration}") Duration refreshTokenExpiration) {
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    public ResponseCookie create(String refreshToken) {
        return ResponseCookie.from(NAME, refreshToken)
                .httpOnly(true) // 자바스크립트가 읽을 수 없다
                .secure(true) // HTTPS로만 보낸다 (localhost는 브라우저가 예외로 허용)
                .sameSite("Strict") // 배포 때 프론트·백엔드 도메인이 다르면 다시 정한다
                .path(PATH)
                .maxAge(refreshTokenExpiration)
                .build();
    }

    // 같은 이름·경로에 Max-Age=0을 보내면 브라우저가 쿠키를 지운다
    public ResponseCookie expire() {
        return ResponseCookie.from(NAME, "")
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(0)
                .build();
    }
}
