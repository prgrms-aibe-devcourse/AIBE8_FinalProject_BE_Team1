package com.readme.domain.collect.api;

import java.time.LocalDateTime;

public record QuotaDecision(QuotaStatus status, LocalDateTime resetAt // 한도가 풀리는 시각(Asia/Seoul)
        ) {
    public boolean allowed() {
        return status == QuotaStatus.ALLOWED;
    }
}
