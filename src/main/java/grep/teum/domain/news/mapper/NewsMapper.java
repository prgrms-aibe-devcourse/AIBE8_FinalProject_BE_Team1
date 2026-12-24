package grep.teum.domain.news.mapper;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.dto.ArticleSaveRequest;
import grep.teum.domain.news.dto.NewsListRow;
import grep.teum.domain.news.dto.RssNewsItem;
import grep.teum.domain.news.dto.newsdata.NewsDataArticle;
import grep.teum.domain.news.dto.newsdata.NewsDataCategoryResult;
import grep.teum.domain.news.dto.newsdata.NewsDataNewsItem;
import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsDataCollectDetailResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.entity.ArticleCategory;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.entity.NewsDataCollectDetail;
import grep.teum.domain.news.entity.NewsEvent;
import grep.teum.domain.news.entity.NewsTag;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsFeed;
import java.time.LocalDateTime;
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

    @Mapping(target = "articleId", source = "articleId")
    @Mapping(target = "title", source = "article.title")
    @Mapping(target = "summary", source = "article.metaDescription")
    @Mapping(target = "publisherName", source = "article", qualifiedByName = "publisherName")
    @Mapping(target = "publisherDomain", source = "article", qualifiedByName = "publisherDomain")
    @Mapping(target = "publishedAt", source = "article", qualifiedByName = "seoulPublishedAt")
    NewsDataNewsItem toNewsDataNewsItem(Long articleId, NewsDataArticle article);

    @Mapping(target = "block", constant = "NEWS")
    NewsArticle toNewsArticle(NewsDataNewsItem item);

    @Mapping(target = "article", source = "newsArticle")
    @Mapping(target = "category", source = "category")
    ArticleCategory toArticleCategory(NewsArticle newsArticle, Category category);

    @Mapping(target = "article", source = "newsArticle")
    @Mapping(target = "keywordId", source = "keywordId")
    NewsTag toNewsTag(NewsArticle newsArticle, Long keywordId);

    @Mapping(target = "sourceId", source = "sourceId")
    @Mapping(target = "guid", source = "article.id")
    @Mapping(target = "title", source = "article.title")
    @Mapping(target = "summary", source = "article.metaDescription")
    @Mapping(target = "link", source = "article.url")
    @Mapping(target = "publishedAt", source = "article", qualifiedByName = "seoulPublishedAt")
    ArticleSaveRequest toArticleSaveRequest(Long sourceId, NewsDataArticle article);

    NewsEvent toNewsEvent(Block block, String repNouns);

    @Mapping(target = "collectLogId", source = "collectLogId")
    @Mapping(target = "category", source = "result.category")
    @Mapping(target = "fetchedCount", source = "result.fetchedArticles")
    @Mapping(target = "savedCount", source = "result.saved")
    @Mapping(target = "duplicateCount", source = "result", qualifiedByName = "duplicateCount")
    @Mapping(target = "skippedCount", source = "result", qualifiedByName = "skippedCount")
    @Mapping(target = "usedCredits", source = "result.usedCredits")
    @Mapping(target = "stopReason", source = "result.stopReason")
    NewsDataCollectDetail toCollectDetail(Long collectLogId, NewsDataCategoryResult result);

    NewsDataCollectDetailResponse toCollectDetailResponse(NewsDataCollectDetail detail);

    List<NewsDataCollectDetailResponse> toCollectDetailResponseList(List<NewsDataCollectDetail> details);

    @Named("duplicateCount")
    default int duplicateCount(NewsDataCategoryResult result) {
        return result.duplicateCount();
    }

    @Named("skippedCount")
    default int skippedCount(NewsDataCategoryResult result) {
        return result.skippedCount();
    }

    @Named("publisherName")
    default String publisherName(NewsDataArticle article) {
        return article.publisherName();
    }

    @Named("publisherDomain")
    default String publisherDomain(NewsDataArticle article) {
        return article.publisherDomain();
    }

    @Named("seoulPublishedAt")
    default LocalDateTime seoulPublishedAt(NewsDataArticle article) {
        return article.toSeoulPublishedAt();
    }

    @Named("shortenSummary")
    default String shortenSummary(String summary) {
        if (summary.codePointCount(0, summary.length()) <= SUMMARY_MAX_LENGTH) {
            return summary;
        }

        int end = summary.offsetByCodePoints(0, SUMMARY_MAX_LENGTH - 1);
        return summary.substring(0, end).stripTrailing() + "…";
    }
}
