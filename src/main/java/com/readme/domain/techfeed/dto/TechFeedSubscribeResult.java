package com.readme.domain.techfeed.dto;

/**
 * created가 true면 이번에 새로 구독했다. 컨트롤러가 201과 200을 나눌 때 쓴다.
 */
public record TechFeedSubscribeResult(Long keywordId, String word, boolean created) {}
