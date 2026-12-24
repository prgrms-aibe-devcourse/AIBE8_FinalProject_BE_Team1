package grep.teum.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.collect.dto.ArticleSaveRequest;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.collect.service.SourceService;
import grep.teum.domain.techfeed.dto.response.GeekNewsArticleResponse;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class GeekNewsServiceTest {

    private static final int PAGE_SIZE = 20;

    @Autowired
    private GeekNewsService geekNewsService;

    @Autowired
    private ArticleService articleService;

    @Autowired
    private SourceService sourceService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long geekNewsSourceId;
    private LocalDateTime now;

    // 로컬 DB에 실제 수집한 GeekNews 글이 있으면 결과에 섞이므로 지우고 시작한다 (테스트가 끝나면 되돌아간다)
    @BeforeEach
    void setUp() {
        geekNewsSourceId = sourceService.findSourceIdByName("GeekNews").orElseThrow();
        articleService.deleteArticlesPublishedBefore(geekNewsSourceId, LocalDateTime.of(9999, 1, 1, 0, 0));
        now = LocalDateTime.now(ZoneId.of("Asia/Seoul")).truncatedTo(ChronoUnit.SECONDS);
    }

    @Test
    void 최근_7일_글만_최신순으로_주고_요약과_출처_이름을_담는다() {
        Long newest = save(geekNewsSourceId, now.minusMinutes(1));
        Long older = save(geekNewsSourceId, now.minusDays(7).plusMinutes(1));
        save(geekNewsSourceId, now.minusDays(7).minusMinutes(1));

        CursorResponse<GeekNewsArticleResponse> page = geekNewsService.getArticles(null);

        assertThat(page.items()).extracting(GeekNewsArticleResponse::id).containsExactly(newest, older);
        GeekNewsArticleResponse article = page.items().getFirst();
        assertThat(article.title()).startsWith("geeknews ");
        assertThat(article.content()).isEqualTo("요약");
        assertThat(article.link()).startsWith("https://news.hada.io/");
        assertThat(article.source()).isEqualTo("GeekNews");
        assertThat(article.date()).isEqualTo(now.minusMinutes(1));
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    void 글은_20개씩_커서로_이어지고_발행_시각이_같은_글도_빠지거나_겹치지_않는다() {
        List<Long> expected = new ArrayList<>();
        // 발행 시각이 같은 25개가 첫 페이지 경계(20번째)에 걸친다
        for (int i = 0; i < 25; i++) {
            expected.add(save(geekNewsSourceId, now.minusHours(1)));
        }
        expected = new ArrayList<>(expected.reversed());
        for (int i = 1; i <= 20; i++) {
            expected.add(save(geekNewsSourceId, now.minusHours(1).minusMinutes(i)));
        }

        List<Long> actual = new ArrayList<>();
        List<Integer> pageSizes = new ArrayList<>();
        String cursor = null;
        CursorResponse<GeekNewsArticleResponse> page;
        do {
            page = geekNewsService.getArticles(cursor);
            page.items().forEach(article -> actual.add(article.id()));
            pageSizes.add(page.items().size());
            cursor = page.nextCursor();
        } while (page.hasNext());

        assertThat(pageSizes).containsExactly(PAGE_SIZE, PAGE_SIZE, 5);
        assertThat(actual).containsExactlyElementsOf(expected);
    }

    @Test
    void 다른_출처의_글은_섞이지_않는다() {
        Long otherSource = sourceService.findSourceIdByName("GeekNews").orElseThrow() + 990_000L;
        save(otherSource, now.minusMinutes(1));
        Long geekNews = save(geekNewsSourceId, now.minusMinutes(2));

        assertThat(geekNewsService.getArticles(null).items())
                .extracting(GeekNewsArticleResponse::id)
                .containsExactly(geekNews);
    }

    @Test
    void 출처가_꺼져_있어도_이미_모은_글은_보여_준다() {
        Long geekNews = save(geekNewsSourceId, now.minusMinutes(1));
        jdbcTemplate.update("UPDATE source SET enabled = false WHERE id = ?", geekNewsSourceId);

        assertThat(geekNewsService.getArticles(null).items())
                .extracting(GeekNewsArticleResponse::id)
                .containsExactly(geekNews);
    }

    @Test
    void GeekNews_출처가_없으면_빈_목록이다() {
        save(geekNewsSourceId, now.minusMinutes(1));
        jdbcTemplate.update("UPDATE source SET name = 'GeekNews 이름 바뀜' WHERE id = ?", geekNewsSourceId);

        CursorResponse<GeekNewsArticleResponse> page = geekNewsService.getArticles(null);

        assertThat(page.items()).isEmpty();
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    void 해석할_수_없는_커서는_거절한다() {
        assertThatThrownBy(() -> geekNewsService.getArticles("!!!"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.ARTICLE_INVALID_CURSOR_EXCEPTION);
    }

    private Long save(Long sourceId, LocalDateTime publishedAt) {
        String guid = UUID.randomUUID().toString();
        return articleService.saveWithoutDuplicateCheck(new ArticleSaveRequest(
                sourceId, guid, "geeknews " + guid, "요약", "https://news.hada.io/" + guid, publishedAt));
    }
}
