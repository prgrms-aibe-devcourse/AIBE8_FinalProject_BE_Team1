package com.readme.domain.techfeed.dto;

/**
 * Hacker News item API 응답 (https://github.com/HackerNews/API). 쓰지 않는 칸(by, score, kids 등)은 받지 않는다.
 * time은 Unix 초, deleted·dead는 해당할 때만 true로 온다.
 */
public record HnApiItem(Long id, String type, String title, String url, Long time, Boolean deleted, Boolean dead) {}
