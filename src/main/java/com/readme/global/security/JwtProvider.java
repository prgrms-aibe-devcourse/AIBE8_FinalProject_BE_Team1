package com.readme.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Access Token을 만들고 읽는다. 토큰에는 회원 ID와 권한만 담는다.
 */
@Component
public class JwtProvider {

    private static final String ROLE_CLAIM = "role";

    private final SecretKey secretKey;
    private final Duration accessTokenExpiration;

    public JwtProvider(
            @Value("${readme.jwt.secret}") String secret,
            @Value("${readme.jwt.access-token-expiration}") Duration accessTokenExpiration) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenExpiration = accessTokenExpiration;
    }

    public String createAccessToken(Long memberId, String role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim(ROLE_CLAIM, role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessTokenExpiration.toMillis()))
                .signWith(secretKey)
                .compact();
    }

    // 서명이 틀리거나 만료된 토큰이면 JwtException을 던진다
    public LoginMember parseAccessToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String role = claims.get(ROLE_CLAIM, String.class);
        if (claims.getSubject() == null || role == null) {
            throw new JwtException("회원 ID나 권한이 없는 토큰");
        }
        return new LoginMember(Long.valueOf(claims.getSubject()), role);
    }
}
