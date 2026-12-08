package com.readme.domain.collect.api;

// dailyLimit가 NULL이면 하루 한도 없음
public record ApiCollectContext(Long sourceId, Long collectLogId, String url, Integer dailyLimit) {}
