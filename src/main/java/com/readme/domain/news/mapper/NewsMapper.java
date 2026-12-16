package com.readme.domain.news.mapper;

import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.news.dto.NewsListRow;
import com.readme.domain.news.dto.RssNewsItem;
import com.readme.domain.news.dto.response.NewsCategoryResponse;
import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Category;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;

@Mapper(componentModel = "spring")
public interface NewsMapper {

    int SUMMARY_MAX_LENGTH = 150;

    @Mapping(target = "id", source = "articleId")
    @Mapping(target = "content", source = "summary", qualifiedByName = "shortenSummary")
    @Mapping(target = "source", source = "publisherName")
    @Mapping(target = "date", source = "publishedAt")
    NewsResponse toResponse(NewsListRow row);

    List<NewsResponse> toResponseList(List<NewsListRow> rows);

    @Mapping(target = "articleId", source = "id")
    RssNewsItem toRssNewsItem(ArticleContent content);

    default NewsCategoryResponse toCategoryResponse(Category category) {
        return new NewsCategoryResponse(category, category.getDisplayName(), category.fileName());
    }

    List<NewsCategoryResponse> toCategoryResponseList(List<Category> categories);

    @Named("shortenSummary")
    default String shortenSummary(String summary) {
        if (summary.codePointCount(0, summary.length()) <= SUMMARY_MAX_LENGTH) {
            return summary;
        }

        int end = summary.offsetByCodePoints(0, SUMMARY_MAX_LENGTH - 1);
        return summary.substring(0, end).stripTrailing() + "…";
    }
}
