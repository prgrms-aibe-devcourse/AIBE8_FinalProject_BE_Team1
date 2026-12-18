package com.readme.domain.collect.api;

public enum QuotaStatus {
    ALLOWED, // 호출 가능

    DAILY_LIMIT_EXCEEDED, // 오늘 호출 한도를 모두 소진. 다음 날 0시까지 제한

    RATE_LIMIT_EXCEEDED // 짧은 시간 한도를 모두 소진. resetAt 뒤에 호출 가능
}
