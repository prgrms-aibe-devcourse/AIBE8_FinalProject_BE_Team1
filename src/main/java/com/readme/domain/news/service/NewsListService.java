package com.readme.domain.news.service;

import com.readme.domain.news.dto.NewsCursor;
import com.readme.domain.news.dto.NewsListRow;
import com.readme.domain.news.dto.response.NewsCategoryResponse;
import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.enums.NewsFeed;
import com.readme.domain.news.mapper.NewsMapper;
import com.readme.domain.news.repository.NewsArticleRepository;
import com.readme.global.response.CursorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsListService {

    private static final int PAGE_SIZE = 20;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Duration BASELINE_FALLBACK = Duration.ofDays(3);

    private final NewsArticleRepository newsArticleRepository;
    private final NewsMapper newsMapper;

    public List<NewsCategoryResponse> getCategories() {
        return newsMapper.toCategoryResponseList(List.of(Category.values()));
    }

    public CursorResponse<NewsResponse> getNews(Category category, Block block, String cursorValue) {
        NewsCursor cursor = NewsCursor.decode(cursorValue);
        List<NewsListRow> rows = findRows(category, block, cursor);

        boolean hasNext = rows.size() > PAGE_SIZE;
        List<NewsListRow> page = hasNext ? rows.subList(0, PAGE_SIZE) : rows;

        List<NewsResponse> items = newsMapper.toResponseList(page);
        String nextCursor = hasNext ? nextCursor(block, page.getLast()) : null;
        return CursorResponse.of(items, nextCursor, hasNext);
    }

    private List<NewsListRow> findRows(Category category, Block block, NewsCursor cursor) {
        Limit limit = Limit.of(PAGE_SIZE + 1);
        if (block == Block.REALTIME) {
            return newsArticleRepository.findRealtimeBlock(
                    block,
                    category,
                    realtimeBaseline(),
                    NewsFeed.ETODAY.getPublisherDomain(),
                    cursor.section(),
                    cursor.publishedAt(),
                    cursor.articleId(),
                    limit);
        }
        return newsArticleRepository.findNewsBlock(block, category, cursor.publishedAt(), cursor.articleId(), limit);
    }

    private String nextCursor(Block block, NewsListRow last) {
        int section = block == Block.REALTIME ? NewsFeed.sectionOf(last.publisherDomain()) : 0;
        return new NewsCursor(section, last.publishedAt(), last.articleId()).encode();
    }

    private LocalDateTime realtimeBaseline() {
        return LocalDateTime.now(SEOUL).minus(BASELINE_FALLBACK);
    }
}
