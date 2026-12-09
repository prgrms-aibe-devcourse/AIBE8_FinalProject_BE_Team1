package com.readme.domain.keyword.dto;

import com.readme.domain.news.Category;
import java.util.Set;

public record KeywordMatchResult(Set<Long> keywordIds, Set<Category> categories, boolean hasCollectKeyword) {}
