package com.readme.domain.job.dto;

import java.time.LocalDateTime;

/**
 * 수집기가 HN에서 받아 넘겨 주는 채용 글 하나. link가 없으면 HN 글 주소를 쓴다.
 */
public record CollectedHnJobPosting(Long hnId, String title, String link, LocalDateTime postedAt) {}
