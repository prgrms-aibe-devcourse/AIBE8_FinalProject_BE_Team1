package com.readme.domain.keyword.dto;

import com.readme.domain.keyword.entity.KeywordType;
import com.readme.domain.news.entity.Category;
import java.util.List;

public record KeywordSeed(String word, KeywordType type, Category category, List<String> aliases) {

    public static KeywordSeed collect(Category category, String word, String... aliases) {
        return new KeywordSeed(word, KeywordType.COLLECT, category, List.of(aliases));
    }

    public static KeywordSeed match(Category category, String word, String... aliases) {
        return new KeywordSeed(word, KeywordType.MATCH, category, List.of(aliases));
    }
}
