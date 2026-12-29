package grep.teum.domain.collect.service;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.dto.ArticleCursor;
import grep.teum.domain.collect.dto.ArticleSaveRequest;
import grep.teum.domain.collect.entity.Article;
import grep.teum.domain.collect.mapper.ArticleMapper;
import grep.teum.domain.collect.repository.ArticleRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import jakarta.validation.Validator;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleService {

    private static final String GUID_UNIQUE_KEY = "uk_article_source_guid";
    private static final int MAX_PAGE_SIZE = 100;

    private final ArticleRepository articleRepository;
    private final ArticleMapper articleMapper;
    private final Validator validator;

    @Transactional
    public Optional<Long> saveIfAbsent(ArticleSaveRequest request) {
        boolean alreadySaved = articleRepository.existsBySourceIdAndGuid(request.sourceId(), request.guid());
        if (alreadySaved) {
            return Optional.empty();
        }

        Long articleId = saveWithoutDuplicateCheck(request);
        return Optional.of(articleId);
    }

    @Transactional
    public Long saveWithoutDuplicateCheck(ArticleSaveRequest request) {
        if (!validator.validate(request).isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);
        }

        Article article = articleMapper.toEntity(request);
        articleRepository.save(article);
        return article.getId();
    }

    @Transactional
    public int deleteArticles(List<Long> articleIds) {
        if (articleIds.isEmpty()) return 0;
        return articleRepository.deleteAllByIds(articleIds);
    }

    @Transactional
    public int deleteArticlesPublishedBefore(Long sourceId, LocalDateTime publishedBefore) {
        if (sourceId == null || publishedBefore == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);
        }
        return articleRepository.deleteAllBySourceIdPublishedBefore(sourceId, publishedBefore);
    }

    public List<ArticleContent> findArticleContents(List<Long> articleIds) {
        if (articleIds.isEmpty()) return List.of();

        List<Article> articles = articleRepository.findAllById(articleIds);
        return articleMapper.toContentList(articles);
    }

    public CursorResponse<ArticleContent> findLatestArticles(
            Long sourceId, LocalDateTime baseline, String cursorValue, int size) {
        if (size <= 0 || size > MAX_PAGE_SIZE) throw new BusinessException(ErrorCode.INVALID_INPUT_EXCEPTION);

        ArticleCursor cursor = ArticleCursor.decode(cursorValue);
        List<Article> articles =
                articleRepository.findLatest(sourceId, baseline, cursor.publishedAt(), cursor.id(), Limit.of(size + 1));
        List<ArticleContent> rows = articleMapper.toContentList(articles);

        boolean hasNext = rows.size() > size;
        List<ArticleContent> items = hasNext ? rows.subList(0, size) : rows;
        String nextCursor = hasNext ? nextCursor(items.getLast()) : null;
        return CursorResponse.of(items, nextCursor, hasNext);
    }

    public Optional<Long> findArticleId(Long sourceId, String guid) {
        return articleRepository.findBySourceIdAndGuid(sourceId, guid).map(Article::getId);
    }

    public boolean existsByLink(String link) {
        return articleRepository.existsByLink(link);
    }

    public Set<String> findSavedGuids(Long sourceId, List<String> guids) {
        if (guids.isEmpty()) return Set.of();
        return articleRepository.findSavedGuids(sourceId, guids);
    }

    public boolean isGuidDuplicate(DataIntegrityViolationException e) {
        return e.getCause() instanceof ConstraintViolationException cause
                && cause.getConstraintName() != null
                && cause.getConstraintName().endsWith(GUID_UNIQUE_KEY);
    }

    private String nextCursor(ArticleContent last) {
        return new ArticleCursor(last.publishedAt(), last.id()).encode();
    }
}
