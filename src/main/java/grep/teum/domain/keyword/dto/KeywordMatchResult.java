package grep.teum.domain.keyword.dto;

import grep.teum.domain.news.enums.Category;
import java.util.Set;

public record KeywordMatchResult(Set<Long> keywordIds, Set<Category> categories, boolean hasCollectKeyword) {}
