package com.readme.domain.collect;

public record ApiCollectContext(Long sourceId, Long collectLogId, String url, Integer dailyLimit // NULL이면 하루 한도 없음
        ) {}
