package com.readme.domain.news.mapper;

import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.news.dto.NewsListRow;
import com.readme.domain.news.dto.RssNewsItem;
import com.readme.domain.news.dto.response.NewsCategoryResponse;
import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.entity.NewsArticle;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsFeed;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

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

    @Mapping(target = "articleId", source = "item.articleId")
    @Mapping(target = "publisherName", source = "feed.publisherName")
    @Mapping(target = "publisherDomain", source = "feed.publisherDomain")
    @Mapping(target = "block", constant = "REALTIME")
    @Mapping(target = "publishedAt", source = "item.publishedAt")
    NewsArticle toNewsArticle(NewsFeed feed, RssNewsItem item);

    @Named("shortenSummary")
    default String shortenSummary(String summary) {
        if (summary.codePointCount(0, summary.length()) <= SUMMARY_MAX_LENGTH) {
            return summary;
        }

        int end = summary.offsetByCodePoints(0, SUMMARY_MAX_LENGTH - 1);
        return summary.substring(0, end).stripTrailing() + "…";
    }
}
