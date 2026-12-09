package com.readme.domain.techfeed.dto;

/**
 * HN 목록에서의 자리(1부터)와 글. 저장하지 않는 글이 빠져도 뒤 글의 자리는 그대로다 (테크 피드 정책 「예외와 경계값」).
 */
public record RankedHnItem(int rank, CollectedHnItem item) {}
