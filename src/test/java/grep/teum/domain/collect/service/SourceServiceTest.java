package grep.teum.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.collect.dto.SourceInfo;
import grep.teum.domain.collect.entity.Article;
import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.domain.collect.enums.TriggerType;
import grep.teum.domain.collect.repository.ArticleRepository;
import grep.teum.domain.collect.repository.CollectLogRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SourceServiceTest {

    // 초기 출처가 지워지지 않게 먼 과거를 쓴다
    private static final LocalDateTime CUTOFF = LocalDateTime.of(2020, 1, 1, 4, 0);

    @Autowired
    private SourceService sourceService;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private CollectLogRepository collectLogRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<Long> sourceIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        for (Long sourceId : sourceIds) {
            jdbcTemplate.update("delete from article where source_id = ?", sourceId);
            jdbcTemplate.update("delete from collect_log where source_id = ?", sourceId);
            jdbcTemplate.update("delete from source where id = ?", sourceId);
        }
    }

    @Test
    void 꺼진_출처도_id_종류_주소를_돌려준다() {
        Source source = saveSource();
        jdbcTemplate.update("update source set enabled = false where id = ?", source.getId());

        assertThat(sourceService.findSource(source.getId()))
                .isEqualTo(new SourceInfo(source.getId(), source.getName(), null, SourceDomain.NEWS, source.getUrl()));
    }

    @Test
    void 없는_출처는_출처를_찾을_수_없다는_예외를_던진다() {
        Source source = saveSource();
        jdbcTemplate.update("delete from source where id = ?", source.getId());

        assertThatThrownBy(() -> sourceService.findSource(source.getId()))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
    }

    @Test
    void 꺼진_출처의_이름으로도_출처_id를_찾는다() {
        // given
        Source source = saveSource();
        jdbcTemplate.update("update source set enabled = false where id = ?", source.getId());

        // when
        Optional<Long> sourceId = sourceService.findSourceIdByName(source.getName());

        // then
        assertThat(sourceId).contains(source.getId());
    }

    @Test
    void 이름이_같은_출처가_없으면_빈_값을_돌려준다() {
        // given
        String name = "없는 출처 " + UUID.randomUUID();

        // when
        Optional<Long> sourceId = sourceService.findSourceIdByName(name);

        // then
        assertThat(sourceId).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "  ")
    void 이름이_null이거나_공백뿐이면_입력값이_올바르지_않다는_예외를_던진다(String name) {
        // when & then
        assertThatThrownBy(() -> sourceService.findSourceIdByName(name))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT_EXCEPTION));
    }

    @Test
    void 출처를_끄고_다시_켜면_DB의_사용_여부가_바뀐다() {
        // given
        Long sourceId = saveSource().getId();

        // when
        sourceService.changeEnabled(sourceId, false);
        boolean enabledAfterOff = isEnabled(sourceId);
        sourceService.changeEnabled(sourceId, true);
        boolean enabledAfterOn = isEnabled(sourceId);

        // then
        assertThat(enabledAfterOff).isFalse();
        assertThat(enabledAfterOn).isTrue();
    }

    @Test
    void 출처를_끄면_끈_시각을_저장하고_다시_꺼도_처음_시각을_유지한다() {
        // given
        Long sourceId = saveSource().getId();

        // when
        sourceService.changeEnabled(sourceId, false);
        LocalDateTime firstDisabledAt = disabledAt(sourceId);
        sourceService.changeEnabled(sourceId, false);

        // then
        assertThat(firstDisabledAt).isNotNull();
        assertThat(disabledAt(sourceId)).isEqualTo(firstDisabledAt);
    }

    @Test
    void 출처를_다시_켜면_끈_시각을_비운다() {
        // given
        Long sourceId = saveSource().getId();
        sourceService.changeEnabled(sourceId, false);

        // when
        sourceService.changeEnabled(sourceId, true);

        // then
        assertThat(disabledAt(sourceId)).isNull();
    }

    @Test
    void 예전_끈_시각이_남은_켜진_출처를_끄면_끈_시각을_새로_저장한다() {
        // given
        Long sourceId = saveSource().getId();
        jdbcTemplate.update("update source set disabled_at = ? where id = ?", CUTOFF, sourceId);

        // when
        sourceService.changeEnabled(sourceId, false);

        // then
        assertThat(disabledAt(sourceId)).isAfter(CUTOFF);
    }

    @Test
    void 기준_시각보다_먼저_끈_기술_블로그와_글을_지우고_수집_기록은_남긴다() {
        // given
        Long sourceId = saveDisabledSource(SourceDomain.TECH_BLOG, CUTOFF.minusSeconds(1));
        saveArticle(sourceId);
        collectLogRepository.save(new CollectLog(sourceId, TriggerType.SCHEDULED, CUTOFF));

        // when
        int deleted = sourceService.deleteTechBlogsDisabledBefore(CUTOFF);

        // then
        assertThat(deleted).isEqualTo(1);
        assertThat(sourceRepository.existsById(sourceId)).isFalse();
        assertThat(countRows("article", sourceId)).isZero();
        assertThat(countRows("collect_log", sourceId)).isEqualTo(1);
    }

    @Test
    void 삭제_대상이_아닌_출처와_글은_지우지_않는다() {
        // given
        Long enabledId = saveSource(SourceDomain.TECH_BLOG).getId();
        Long notExpiredId = saveDisabledSource(SourceDomain.TECH_BLOG, CUTOFF);
        Long unknownTimeId = saveDisabledSource(SourceDomain.TECH_BLOG, null);
        Long newsId = saveDisabledSource(SourceDomain.NEWS, CUTOFF.minusDays(1));
        List<Long> keptIds = List.of(enabledId, notExpiredId, unknownTimeId, newsId);
        keptIds.forEach(this::saveArticle);

        // when
        int deleted = sourceService.deleteTechBlogsDisabledBefore(CUTOFF);

        // then
        assertThat(deleted).isZero();
        assertThat(sourceRepository.findAllById(keptIds)).hasSize(4);
        assertThat(keptIds)
                .allSatisfy(id -> assertThat(countRows("article", id)).isEqualTo(1));
    }

    private Long saveDisabledSource(SourceDomain domain, LocalDateTime disabledAt) {
        Long sourceId = saveSource(domain).getId();
        jdbcTemplate.update("update source set enabled = false, disabled_at = ? where id = ?", disabledAt, sourceId);
        return sourceId;
    }

    private void saveArticle(Long sourceId) {
        articleRepository.save(
                new Article(sourceId, "guid", "제목", "요약", "https://blog.example.com/" + sourceId, CUTOFF));
    }

    private int countRows(String table, Long sourceId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from " + table + " where source_id = ?", Integer.class, sourceId);
    }

    private LocalDateTime disabledAt(Long sourceId) {
        return sourceRepository.findById(sourceId).orElseThrow().getDisabledAt();
    }

    private boolean isEnabled(Long sourceId) {
        return sourceRepository.findById(sourceId).orElseThrow().isEnabled();
    }

    private Source saveSource() {
        return saveSource(SourceDomain.NEWS);
    }

    private Source saveSource(SourceDomain domain) {
        Source source = sourceRepository.save(new Source(
                "테스트 출처 " + UUID.randomUUID(),
                null,
                "https://news.example.com/" + UUID.randomUUID() + "/rss",
                SourceFormat.RSS_2_0,
                domain,
                "0 0 * * * *",
                null,
                null,
                Source.DEFAULT_SUMMARY_MAX_LENGTH));
        sourceIds.add(source.getId());
        return source;
    }
}
