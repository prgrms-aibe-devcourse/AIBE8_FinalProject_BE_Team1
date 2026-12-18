package com.readme.domain.news.service.newsdata;

import com.readme.domain.news.enums.Category;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "readme.newsdata")
public record NewsDataProperties(String language, Map<Category, String> categories) {

    public NewsDataProperties {
        categories = categories == null ? Map.of() : Map.copyOf(categories);
        validateNoEtc(categories);
        validateAllConfigured(categories);
    }

    private static void validateNoEtc(Map<Category, String> categories) {
        if (categories.containsKey(Category.ETC)) {
            throw new BusinessException(
                    ErrorCode.NEWSDATA_ETC_CATEGORY_CONFIGURED_EXCEPTION, Map.of("categories", Category.ETC.name()));
        }
    }

    private static void validateAllConfigured(Map<Category, String> categories) {

        List<Category> missing = Arrays.stream(Category.values())
                .filter(category -> category != Category.ETC)
                .filter(category -> !categories.containsKey(category))
                .toList();

        if (!missing.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.NEWSDATA_CATEGORY_NOT_CONFIGURED_EXCEPTION,
                    Map.of("categories", missing.stream().map(Category::name).collect(Collectors.joining(","))));
        }
    }

    public Optional<String> newsDataCategoryOf(Category category) {
        return Optional.ofNullable(categories.get(category));
    }
}
