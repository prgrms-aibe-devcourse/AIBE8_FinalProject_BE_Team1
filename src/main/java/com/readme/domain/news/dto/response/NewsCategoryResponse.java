package com.readme.domain.news.dto.response;

import com.readme.domain.news.enums.Category;

public record NewsCategoryResponse(Category category, String name, String fileName) {
}
