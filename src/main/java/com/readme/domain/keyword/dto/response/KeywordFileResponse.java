package com.readme.domain.keyword.dto.response;

import com.readme.domain.news.enums.Category;
import java.util.List;

public record KeywordFileResponse(Category category, List<KeywordItem> keywords) {

    public record KeywordItem(Long keywordId, String word) {}
}
