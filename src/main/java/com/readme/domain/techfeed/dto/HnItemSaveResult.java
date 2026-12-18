package com.readme.domain.techfeed.dto;

/**
 * 두 수를 더하면 받은 글 수가 된다. collect_log의 saved_count·duplicate_count에 그대로 쓴다.
 */
public record HnItemSaveResult(int savedCount, int duplicateCount) {}
