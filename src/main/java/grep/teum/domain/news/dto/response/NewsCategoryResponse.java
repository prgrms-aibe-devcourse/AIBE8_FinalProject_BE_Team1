package grep.teum.domain.news.dto.response;

import grep.teum.domain.news.enums.Category;

public record NewsCategoryResponse(Category category, String name, String fileName) {}
