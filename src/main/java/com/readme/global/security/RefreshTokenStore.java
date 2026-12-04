package com.readme.global.security;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Refresh Token을 Redis에 보관한다. 키는 토큰, 값은 회원 ID이고 14일이 지나면 Redis가 지운다.
 */
@Component
public class RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh_token:";
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final Duration refreshTokenExpiration;

    public RefreshTokenStore(
            StringRedisTemplate redisTemplate,
            @Value("${readme.jwt.refresh-token-expiration}") Duration refreshTokenExpiration) {
        this.redisTemplate = redisTemplate;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    // 추측할 수 없는 임의 값으로 토큰을 만들어 저장하고 돌려준다
    public String createRefreshToken(Long memberId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redisTemplate.opsForValue().set(KEY_PREFIX + refreshToken, String.valueOf(memberId), refreshTokenExpiration);
        return refreshToken;
    }

    // 꺼내면서 바로 지운다 (GETDEL). 같은 토큰으로 동시에 요청해도 한 번만 꺼낼 수 있다
    public Optional<Long> getMemberIdAndDelete(String refreshToken) {
        String memberId = redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + refreshToken);
        return Optional.ofNullable(memberId).map(Long::valueOf);
    }

    public void delete(String refreshToken) {
        redisTemplate.delete(KEY_PREFIX + refreshToken);
    }
}
