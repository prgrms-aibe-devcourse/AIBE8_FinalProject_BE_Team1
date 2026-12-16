package com.readme.domain.techfeed.dto;

/**
 * HN 인기글 목록에서의 자리(1부터). 저장하지 않는 글이 빠져도 뒤 글의 자리는 그대로다 (테크 피드 정책 「예외와 경계값」).
 * 이미 저장한 글도 상세를 다시 부르지 않고 이 자리로 순위만 바꾼다.
 */
public record HnTopRank(Long hnId, int rank) {}
