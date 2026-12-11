package com.readme.domain.collect.dto;

import java.util.List;

public record CollectCompletedEvent(Long sourceId, List<Long> newArticleIds) {}
