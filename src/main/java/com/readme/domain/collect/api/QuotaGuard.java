package com.readme.domain.collect.api;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * API 출처의 호출 수를 Redis로 세고 한도를 넘으면 막는다. 수집기는 API를 부르기 전마다 tryAcquire를 부른다.
 * 하루 한도는 source.daily_limit, 짧은 시간 한도(예: NewsData 15분 30번)는 수집기가 값을 넘긴다.
 */
@Component
@RequiredArgsConstructor
public class QuotaGuard {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final long NO_LIMIT = -1;

    // 두 한도를 확인하고 둘 다 통과할 때만 두 카운터를 올린다. 한 스크립트라 동시에 불러도 한도를 넘지 않는다
    // 반환: {0} 허락 · {1} 하루 한도 · {2, 남은 ms} 짧은 시간 한도
    @SuppressWarnings("rawtypes")
    private static final RedisScript<List> TRY_ACQUIRE = RedisScript.of("""
            local dailyLimit = tonumber(ARGV[1])
            local rateLimit = tonumber(ARGV[3])
            if dailyLimit >= 0 and tonumber(redis.call('GET', KEYS[1]) or '0') >= dailyLimit then
                return {1}
            end
            if rateLimit >= 0 then
                if tonumber(redis.call('GET', KEYS[2]) or '0') >= rateLimit then
                    return {2, redis.call('PTTL', KEYS[2])}
                end
                if redis.call('INCR', KEYS[2]) == 1 then
                    redis.call('PEXPIRE', KEYS[2], ARGV[4])
                end
            end
            if redis.call('INCR', KEYS[1]) == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[2])
            end
            return {0}
            """, List.class);

    private final StringRedisTemplate redisTemplate;

    // 하루 한도만 있는 출처
    public QuotaDecision tryAcquire(ApiCollectContext context) {
        return tryAcquire(context.sourceId(), context.dailyLimit(), NO_LIMIT, Duration.ZERO);
    }

    // 하루 한도와 짧은 시간 한도가 함께 있는 출처
    public QuotaDecision tryAcquire(ApiCollectContext context, int rateLimit, Duration ratePeriod) {
        return tryAcquire(context.sourceId(), context.dailyLimit(), rateLimit, ratePeriod);
    }

    // 오늘 호출 수. 실행 시작과 끝의 차이로 collect_log.call_count를 계산한다
    public int todayCount(Long sourceId) {
        String count = redisTemplate.opsForValue().get(dailyKey(sourceId, LocalDate.now(SEOUL)));
        return count == null ? 0 : Integer.parseInt(count);
    }

    private QuotaDecision tryAcquire(Long sourceId, Integer dailyLimit, long rateLimit, Duration ratePeriod) {
        LocalDateTime now = LocalDateTime.now(SEOUL);
        LocalDateTime tomorrow = now.toLocalDate().plusDays(1).atStartOfDay();
        List<?> result = redisTemplate.execute(
                TRY_ACQUIRE,
                List.of(dailyKey(sourceId, now.toLocalDate()), rateKey(sourceId)),
                String.valueOf(dailyLimit == null ? NO_LIMIT : dailyLimit),
                String.valueOf(Duration.between(now, tomorrow).toMillis()),
                String.valueOf(rateLimit),
                String.valueOf(ratePeriod.toMillis()));

        long code = (Long) result.get(0);
        if (code == 1) {
            return new QuotaDecision(QuotaStatus.DAILY_LIMIT_EXCEEDED, tomorrow);
        }
        if (code == 2) {
            long remainingMillis = (Long) result.get(1);
            return new QuotaDecision(QuotaStatus.RATE_LIMIT_EXCEEDED, now.plus(Duration.ofMillis(remainingMillis)));
        }
        return new QuotaDecision(QuotaStatus.ALLOWED, null);
    }

    private String dailyKey(Long sourceId, LocalDate date) {
        return "quota:" + sourceId + ":" + date;
    }

    private String rateKey(Long sourceId) {
        return "quota:" + sourceId + ":rate";
    }
}
