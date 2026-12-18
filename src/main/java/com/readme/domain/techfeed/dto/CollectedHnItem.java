package com.readme.domain.techfeed.dto;

import java.time.LocalDateTime;

/**
 * 수집기가 HN에서 받아 넘겨 주는 글. 인기글인지 최신글인지는 어느 목록에 들어 있는지로 구분한다.
 */
public record CollectedHnItem(Long hnId, String title, String link, LocalDateTime postedAt) {}
