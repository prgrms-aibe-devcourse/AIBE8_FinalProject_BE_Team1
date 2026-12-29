package grep.teum.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.dto.ArticleSaveRequest;
import grep.teum.domain.collect.entity.Article;
import grep.teum.domain.collect.repository.ArticleRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class ArticleServiceTest {

    private static final Long SOURCE_ID = -1L;
    private static final Long OTHER_SOURCE_ID = -2L;
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 14, 10, 0);

    @Autowired
    private ArticleService articleService;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @AfterEach
    void deleteData() {
        jdbcTemplate.update("delete from article where source_id in (?, ?)", SOURCE_ID, OTHER_SOURCE_ID);
    }

    @Test
    void 새_글이면_요청한_값으로_저장하고_ID를_돌려준다() {
        Optional<Long> id = articleService.saveIfAbsent(request("guid-1", "제목"));

        assertThat(id).isPresent();
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select source_id, guid, title, summary, link, published_at from article where id = ?", id.get());
        assertThat(row)
                .containsEntry("source_id", SOURCE_ID)
                .containsEntry("guid", "guid-1")
                .containsEntry("title", "제목")
                .containsEntry("summary", "요약")
                .containsEntry("link", "https://example.com")
                .containsEntry("published_at", PUBLISHED_AT);
    }

    @Test
    void 같은_출처에_같은_guid가_있으면_빈_값을_돌려준다() {
        articleService.saveWithoutDuplicateCheck(request("guid-1", "제목"));

        Optional<Long> id = articleService.saveIfAbsent(request("guid-1", "다른 제목"));

        assertThat(id).isEmpty();
        assertThat(articleCount()).isEqualTo(1);
    }

    @Test
    void 출처와_guid로_저장된_글의_ID를_찾고_없으면_빈_값을_돌려준다() {
        Long savedId = articleService.saveWithoutDuplicateCheck(request("guid-1", "제목"));

        assertThat(articleService.findArticleId(SOURCE_ID, "guid-1")).contains(savedId);
        assertThat(articleService.findArticleId(SOURCE_ID, "guid-2")).isEmpty();
        assertThat(articleService.findArticleId(OTHER_SOURCE_ID, "guid-1")).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("invalidRequests")
    void 저장_조건을_어기면_저장하지_않고_입력값_예외를_던진다(ArticleSaveRequest request) {
        assertThatThrownBy(() -> articleService.saveWithoutDuplicateCheck(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION);
        assertThat(articleCount()).isZero();
    }

    static Stream<ArticleSaveRequest> invalidRequests() {
        return Stream.of(
                new ArticleSaveRequest(null, "guid-1", "제목", "요약", "https://example.com", PUBLISHED_AT),
                new ArticleSaveRequest(SOURCE_ID, " ", "제목", "요약", "https://example.com", PUBLISHED_AT),
                new ArticleSaveRequest(SOURCE_ID, "guid-1", null, "요약", "https://example.com", PUBLISHED_AT),
                new ArticleSaveRequest(SOURCE_ID, "guid-1", "제목", "", "https://example.com", PUBLISHED_AT),
                new ArticleSaveRequest(SOURCE_ID, "guid-1", "제목", "요약", null, PUBLISHED_AT),
                new ArticleSaveRequest(SOURCE_ID, "guid-1", "제목", "요약", "https://example.com", null),
                new ArticleSaveRequest(SOURCE_ID, "a".repeat(501), "제목", "요약", "https://example.com", PUBLISHED_AT),
                new ArticleSaveRequest(SOURCE_ID, "guid-1", "a".repeat(501), "요약", "https://example.com", PUBLISHED_AT),
                new ArticleSaveRequest(
                        SOURCE_ID, "guid-1", "제목", "a".repeat(1001), "https://example.com", PUBLISHED_AT),
                new ArticleSaveRequest(SOURCE_ID, "guid-1", "제목", "요약", "a".repeat(501), PUBLISHED_AT));
    }

    @Test
    void 길이는_코드_포인트로_세서_최대_길이까지_저장한다() {
        String title = "😀".repeat(500);

        Long id = articleService.saveWithoutDuplicateCheck(request("guid-1", title));

        assertThat(jdbcTemplate.queryForObject("select title from article where id = ?", String.class, id))
                .isEqualTo(title);
    }

    @Test
    void 바깥_트랜잭션이_롤백되면_글도_저장되지_않는다() {
        transactionTemplate.executeWithoutResult(status -> {
            articleService.saveWithoutDuplicateCheck(request("guid-1", "제목"));
            status.setRollbackOnly();
        });

        assertThat(articleCount()).isZero();
    }

    @Test
    void 저장된_guid만_골라서_돌려준다() {
        articleService.saveWithoutDuplicateCheck(request("guid-1", "제목"));

        assertThat(articleService.findSavedGuids(SOURCE_ID, List.of("guid-1", "guid-2")))
                .containsExactly("guid-1");
    }

    @Test
    void 빈_목록을_조회하면_빈_집합을_돌려준다() {
        assertThat(articleService.findSavedGuids(SOURCE_ID, List.of())).isEmpty();
    }

    @Test
    void 같은_글을_다시_저장한_예외는_guid_중복으로_판별한다() {
        articleService.saveWithoutDuplicateCheck(request("guid-1", "제목"));

        assertThatThrownBy(() -> articleService.saveWithoutDuplicateCheck(request("guid-1", "제목")))
                .isInstanceOfSatisfying(
                        DataIntegrityViolationException.class,
                        e -> assertThat(articleService.isGuidDuplicate(e)).isTrue());
    }

    @Test
    void 다른_DB_오류는_guid_중복으로_판별하지_않는다() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                        "insert into article (source_id, guid, title, summary, link, published_at)"
                                + " values (?, 'guid-1', null, '요약', 'https://example.com', now())",
                        SOURCE_ID))
                .isInstanceOfSatisfying(
                        DataIntegrityViolationException.class,
                        e -> assertThat(articleService.isGuidDuplicate(e)).isFalse());
    }

    @Test
    void ID_목록으로_글의_여섯_필드를_조회하고_없는_ID는_제외한다() {
        Long firstId = articleRepository
                .save(new Article(SOURCE_ID, "content-1", "첫 제목", "첫 요약", "https://example.com/1", PUBLISHED_AT))
                .getId();
        Long secondId = articleRepository
                .save(new Article(SOURCE_ID, "content-2", "둘째 제목", "둘째 요약", "https://example.com/2", PUBLISHED_AT))
                .getId();

        assertThat(articleService.findArticleContents(List.of(secondId, -1L, firstId)))
                .containsExactlyInAnyOrder(
                        new ArticleContent(firstId, SOURCE_ID, "첫 제목", "첫 요약", "https://example.com/1", PUBLISHED_AT),
                        new ArticleContent(
                                secondId, SOURCE_ID, "둘째 제목", "둘째 요약", "https://example.com/2", PUBLISHED_AT));
    }

    @Test
    void 받은_ID의_글만_지우고_실제로_지운_수를_돌려준다() {
        // given
        Long firstId = articleService.saveWithoutDuplicateCheck(request("guid-1", "첫 제목"));
        Long secondId = articleService.saveWithoutDuplicateCheck(request("guid-2", "둘째 제목"));
        articleService.saveWithoutDuplicateCheck(request("guid-3", "남는 제목"));

        // when
        int deleted = articleService.deleteArticles(List.of(firstId, secondId, -1L));

        // then
        assertThat(deleted).isEqualTo(2);
        assertThat(articleService.findSavedGuids(SOURCE_ID, List.of("guid-1", "guid-2", "guid-3")))
                .containsExactly("guid-3");
    }

    @Test
    void 다른_출처에_같은_링크가_있어도_true를_돌려준다() {
        articleService.saveWithoutDuplicateCheck(
                new ArticleSaveRequest(OTHER_SOURCE_ID, "guid-1", "제목", "요약", "https://example.com", PUBLISHED_AT));

        assertThat(articleService.existsByLink("https://example.com")).isTrue();
    }

    @Test
    void 표기만_다른_링크는_false를_돌려준다() {
        articleService.saveWithoutDuplicateCheck(request("guid-1", "제목"));

        assertThat(articleService.existsByLink("https://example.com/")).isFalse();
        assertThat(articleService.existsByLink("http://example.com")).isFalse();
    }

    @Test
    void 링크가_null이면_false를_돌려준다() {
        articleService.saveWithoutDuplicateCheck(request("guid-1", "제목"));

        assertThat(articleService.existsByLink(null)).isFalse();
    }

    private ArticleSaveRequest request(String guid, String title) {
        return new ArticleSaveRequest(SOURCE_ID, guid, title, "요약", "https://example.com", PUBLISHED_AT);
    }

    private int articleCount() {
        return jdbcTemplate.queryForObject(
                "select count(*) from article where source_id = ?", Integer.class, SOURCE_ID);
    }
}
