package com.readme.domain.job.dto;

/**
 * 세 수를 더하면 받은 공고 수가 된다. 갱신한 공고는 새로 저장하지 않았으므로 collect_log의 duplicate_count에 더해 쓴다.
 */
public record JobPostingSaveResult(int savedCount, int updatedCount, int duplicateCount) {}
