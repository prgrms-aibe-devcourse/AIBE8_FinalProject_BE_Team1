package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;

import com.readme.domain.collect.entity.Article;
import com.readme.domain.collect.entity.CollectLog;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.CollectStatus;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.enums.SourceFormat;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.domain.collect.repository.ArticleRepository;
import com.readme.domain.collect.repository.SourceRepository;
import com.readme.domain.collect.rss.FeedItem;
import com.readme.domain.collect.rss.RssReader;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;

@SpringBootTest
class CollectServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 9, 10, 0);

    @Autowired
    private CollectService collectService;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private RssReader rssReader;

    @MockitoSpyBean
    private ArticleRepository articleRepository;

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
    void 수집하면_글을_저장하고_건수와_서울_시각을_남긴다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString()))
                .willReturn(List.of(item("글A", "<p>요약 A</p>"), item("글B", "<p>요약 B</p>"), item("글C", "<p><br></p>")));
        LocalDateTime before = LocalDateTime.now(SEOUL);

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.SUCCESS);
        assertThat(collectLog.getSavedCount()).isEqualTo(2);
        assertThat(collectLog.getDuplicateCount()).isZero();
        assertThat(collectLog.getSkippedCount()).isEqualTo(1);
        assertThat(collectLog.getStartedAt()).isBetween(before, LocalDateTime.now(SEOUL));
        assertThat(collectLog.getFinishedAt()).isBetween(collectLog.getStartedAt(), LocalDateTime.now(SEOUL));
        assertThat(articleCount(source)).isEqualTo(2);
    }

    @Test
    void 같은_피드를_다시_수집하면_중복으로_센다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willReturn(List.of(item("글A", "요약 A"), item("글B", "요약 B")));
        collectService.collect(source.getId(), TriggerType.SCHEDULED);

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.SCHEDULED);

        assertThat(collectLog.getSavedCount()).isZero();
        assertThat(collectLog.getDuplicateCount()).isEqualTo(2);
        assertThat(articleCount(source)).isEqualTo(2);
    }

    @Test
    void 중복_검사_뒤_다른_수집이_먼저_저장한_글만_중복으로_세고_나머지는_저장한다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willReturn(List.of(item("글A", "요약 A"), item("글B", "요약 B")));
        // 중복 검사에서 글A가 없다고 본 직후 다른 수집이 글A를 먼저 저장한 상황을 만든다
        doAnswer(invocation -> {
                    articleRepository.save(
                            new Article(source.getId(), "글A", "제목", "요약", "https://blog.example.com/글A", PUBLISHED_AT));
                    return Set.of();
                })
                .when(articleRepository)
                .findSavedGuids(anyLong(), any());

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.SUCCESS);
        assertThat(collectLog.getSavedCount()).isEqualTo(1);
        assertThat(collectLog.getDuplicateCount()).isEqualTo(1);
        assertThat(articleCount(source)).isEqualTo(2);
    }

    @Test
    void 피드를_읽지_못하면_ErrorCode_문장으로_FAILED를_남긴다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willThrow(new BusinessException(ErrorCode.FEED_READ_FAILED_EXCEPTION));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(collectLog.getErrorMessage()).isEqualTo("피드를 읽지 못했습니다.");
        assertThat(collectLog.getFinishedAt()).isNotNull();
    }

    @Test
    void 코드_실수로_예외가_나면_예외_이름으로_FAILED를_남긴다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willThrow(new IllegalStateException("select ... in (?,?,?)"));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(collectLog.getErrorMessage()).isEqualTo("IllegalStateException");
    }

    @Test
    void 없는_출처는_기록_없이_거절한다() {
        assertThatThrownBy(() -> collectService.collect(Long.MAX_VALUE, TriggerType.MANUAL))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 꺼진_출처는_기록_없이_거절한다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        ReflectionTestUtils.setField(source, "enabled", false);
        sourceRepository.save(source);

        assertThatThrownBy(() -> collectService.collect(source.getId(), TriggerType.MANUAL))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SOURCE_DISABLED_EXCEPTION);
        assertThat(collectLogCount(source)).isZero();
    }

    @Test
    void API_출처는_기록_없이_거절한다() {
        Source source = saveSource(SourceFormat.API);

        assertThatThrownBy(() -> collectService.collect(source.getId(), TriggerType.MANUAL))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(collectLogCount(source)).isZero();
    }

    private Source saveSource(SourceFormat format) {
        String url = "https://blog.example.com/" + UUID.randomUUID() + "/rss";
        Source source = sourceRepository.save(new Source(
                "테스트 출처",
                url,
                format,
                SourceDomain.TECH_BLOG,
                "0 0 * * * *",
                null,
                null,
                Source.DEFAULT_SUMMARY_MAX_LENGTH));
        sourceIds.add(source.getId());
        return source;
    }

    private static FeedItem item(String guid, String summary) {
        return new FeedItem(guid, guid + " 제목", summary, "https://blog.example.com/" + guid, PUBLISHED_AT);
    }

    private int articleCount(Source source) {
        return jdbcTemplate.queryForObject(
                "select count(*) from article where source_id = ?", Integer.class, source.getId());
    }

    private int collectLogCount(Source source) {
        return jdbcTemplate.queryForObject(
                "select count(*) from collect_log where source_id = ?", Integer.class, source.getId());
    }
}
