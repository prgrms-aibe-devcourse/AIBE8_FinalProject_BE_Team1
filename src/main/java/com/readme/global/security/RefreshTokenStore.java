package com.readme.global.security;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Refresh Token을 Redis에 보관한다. 키는 토큰, 값은 회원 ID이고 14일이 지나면 Redis가 지운다.
 * 회원 한 명의 토큰을 한꺼번에 지울 수 있게(모든 기기 로그아웃) 회원별 토큰 목록(Set)도 함께 둔다.
 */
@Component
public class RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh_token:";
    private static final String MEMBER_TOKENS_KEY_PREFIX = "member_refresh_tokens:";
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
        // 목록은 마지막 토큰과 함께 사라지도록 만료 시간을 다시 맞춘다. 만료된 토큰이 목록에 남아도 지울 때 문제없다
        String memberTokensKey = MEMBER_TOKENS_KEY_PREFIX + memberId;
        redisTemplate.opsForSet().add(memberTokensKey, refreshToken);
        redisTemplate.expire(memberTokensKey, refreshTokenExpiration);
        return refreshToken;
    }

    // 꺼내면서 바로 지운다 (GETDEL). 같은 토큰으로 동시에 요청해도 한 번만 꺼낼 수 있다
    public Optional<Long> getMemberIdAndDelete(String refreshToken) {
        Optional<Long> memberId = Optional.ofNullable(
                        redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + refreshToken))
                .map(Long::valueOf);
        memberId.ifPresent(id -> redisTemplate.opsForSet().remove(MEMBER_TOKENS_KEY_PREFIX + id, refreshToken));
        return memberId;
    }

    public void delete(String refreshToken) {
        getMemberIdAndDelete(refreshToken);
    }

    // 모든 기기 로그아웃: 그 회원의 토큰을 전부 지운다 (탈퇴, 비밀번호 변경)
    public void deleteAll(Long memberId) {
        String memberTokensKey = MEMBER_TOKENS_KEY_PREFIX + memberId;
        Set<String> refreshTokens = redisTemplate.opsForSet().members(memberTokensKey);
        if (refreshTokens != null && !refreshTokens.isEmpty()) {
            redisTemplate.delete(
                    refreshTokens.stream().map(token -> KEY_PREFIX + token).toList());
        }
        redisTemplate.delete(memberTokensKey);
    }
}
