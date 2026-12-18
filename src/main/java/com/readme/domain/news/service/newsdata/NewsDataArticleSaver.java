package com.readme.domain.news.service.newsdata;

import com.readme.domain.collect.service.ArticleService;
import com.readme.domain.news.dto.NewsDataArticle;
import com.readme.domain.news.mapper.NewsMapper;
import com.readme.domain.news.service.NewsArticleService;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsDataArticleSaver {

    private final ArticleService articleService;
    private final NewsArticleService newsArticleService;
    private final NewsMapper newsMapper;

    @Transactional
    public boolean save(Long sourceId, NewsDataArticle article) {
        Optional<Long> articleId = articleService.saveIfAbsent(newsMapper.toArticleSaveRequest(sourceId, article));
        if (articleId.isEmpty()) {
            return false;
        }
        newsArticleService.createNewsDataArticle(newsMapper.toNewsDataNewsItem(articleId.get(), article));
        return true;
    }
}
