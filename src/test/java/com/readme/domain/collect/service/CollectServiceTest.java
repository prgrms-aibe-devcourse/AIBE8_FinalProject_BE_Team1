package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollector;
import com.readme.domain.collect.api.QuotaGuard;
import com.readme.domain.collect.dto.CollectCompletedEvent;
import com.readme.domain.collect.dto.CollectResult;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@RecordApplicationEvents
class CollectServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 9, 10, 0);

    @Autowired
    private CollectService collectService;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private FakeApiCollector fakeApiCollector;

    @Autowired
    private CollectLogStatusRecorder collectLogStatusRecorder;

    @Autowired
    private ApplicationEvents applicationEvents;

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
            redisTemplate.delete("quota:" + sourceId + ":" + LocalDate.now(SEOUL));
            redisTemplate.delete("quota:" + sourceId + ":rate");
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
        assertThat(collectLog.getCallCount()).isNull();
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
                    TransactionTemplate otherCollect = new TransactionTemplate(transactionManager);
                    otherCollect.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                    otherCollect.executeWithoutResult(status -> articleRepository.save(new Article(
                            source.getId(), "글A", "제목", "요약", "https://blog.example.com/글A", PUBLISHED_AT)));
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
    void 저장_조건을_어긴_글은_제외로_세고_나머지는_저장한다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        FeedItem longTitle =
                new FeedItem("글A", "a".repeat(501), "요약 A", null, "https://blog.example.com/글A", PUBLISHED_AT);
        given(rssReader.read(anyString())).willReturn(List.of(longTitle, item("글B", "요약 B")));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.SUCCESS);
        assertThat(collectLog.getSavedCount()).isEqualTo(1);
        assertThat(collectLog.getSkippedCount()).isEqualTo(1);
        assertThat(articleCount(source)).isEqualTo(1);
    }

    @Test
    void 중복이_아닌_DB_제약_오류는_중복으로_세지_않고_FAILED를_남긴다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willReturn(List.of(item("글A", "요약 A"), item("글B", "요약 B")));
        doThrow(new DataIntegrityViolationException("다른 제약 위반"))
                .when(articleRepository)
                .save(argThat((Article article) -> article.getGuid().equals("글B")));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(collectLog.getErrorMessage()).isEqualTo("DataIntegrityViolationException");
        assertThat(articleCount(source)).isEqualTo(1);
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
    void API_출처를_수집하면_수집기_결과와_호출_수를_남긴다() {
        Source source = saveSource(SourceFormat.API, 100, FakeApiCollector.KEY);
        fakeApiCollector.willReturn(3, new CollectResult(5, 2, 1));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.SUCCESS);
        assertThat(collectLog.getSavedCount()).isEqualTo(5);
        assertThat(collectLog.getDuplicateCount()).isEqualTo(2);
        assertThat(collectLog.getSkippedCount()).isEqualTo(1);
        assertThat(collectLog.getCallCount()).isEqualTo(3);
        assertThat(savedCallCount(collectLog)).isEqualTo(3);
    }

    @Test
    void API_수집기가_중간에_실패해도_그때까지의_호출_수를_남긴다() {
        Source source = saveSource(SourceFormat.API, 100, FakeApiCollector.KEY);
        fakeApiCollector.willThrow(2, new IllegalStateException("API 응답을 읽지 못함"));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(collectLog.getErrorMessage()).isEqualTo("IllegalStateException");
        assertThat(collectLog.getCallCount()).isEqualTo(2);
        assertThat(savedCallCount(collectLog)).isEqualTo(2);
    }

    @Test
    void 등록되지_않은_수집기_키면_FAILED와_호출_수_0을_남긴다() {
        Source source = saveSource(SourceFormat.API, 100, "UNKNOWN_API");

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(collectLog.getErrorMessage()).isEqualTo("출처에 맞는 API 수집기를 찾을 수 없습니다.");
        assertThat(collectLog.getCallCount()).isZero();
    }

    @Test
    void API_수집기에_출처_정보와_수집_기록_id를_넘긴다() {
        Source source = saveSource(SourceFormat.API, 100, FakeApiCollector.KEY);
        fakeApiCollector.willReturn(0, new CollectResult(0, 0, 0));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(fakeApiCollector.receivedContext)
                .isEqualTo(new ApiCollectContext(source.getId(), collectLog.getId(), source.getUrl(), 100));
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
    void 같은_출처를_동시에_수집하면_뒤의_실행은_LOCKED를_남긴다() throws Exception {
        Source source = saveSource(SourceFormat.RSS_2_0);
        CountDownLatch reading = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        given(rssReader.read(anyString())).willAnswer(invocation -> {
            reading.countDown();
            release.await(5, TimeUnit.SECONDS);
            return List.of(item("글A", "요약 A"));
        });
        CompletableFuture<CollectLog> first =
                CompletableFuture.supplyAsync(() -> collectService.collect(source.getId(), TriggerType.SCHEDULED));
        assertThat(reading.await(5, TimeUnit.SECONDS)).isTrue();

        CollectLog second = collectService.collect(source.getId(), TriggerType.SCHEDULED);
        release.countDown();

        assertThat(second.getStatus()).isEqualTo(CollectStatus.LOCKED);
        assertThat(second.getErrorMessage()).isEqualTo("이미 수집 중인 출처입니다.");
        assertThat(second.getFinishedAt()).isEqualTo(second.getStartedAt());
        assertThat(second.getSavedCount()).isZero();
        assertThat(second.getCallCount()).isNull();
        assertThat(first.get(5, TimeUnit.SECONDS).getStatus()).isEqualTo(CollectStatus.SUCCESS);
        assertThat(collectLogCount(source)).isEqualTo(2);
    }

    @Test
    void 수집이_실패해도_끝나면_같은_출처를_다시_수집할_수_있다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString()))
                .willThrow(new BusinessException(ErrorCode.FEED_READ_FAILED_EXCEPTION))
                .willReturn(List.of(item("글A", "요약 A")));

        CollectLog failed = collectService.collect(source.getId(), TriggerType.SCHEDULED);
        CollectLog retried = collectService.collect(source.getId(), TriggerType.SCHEDULED);

        assertThat(failed.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(retried.getStatus()).isEqualTo(CollectStatus.SUCCESS);
    }

    @Test
    void RSS_수집이_성공하면_새로_저장한_글_id를_담아_이벤트를_한_번_보낸다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString()))
                .willReturn(List.of(item("글A", "요약 A"), item("글B", "요약 B"), item("글C", "<p><br></p>")));

        collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(completedEvents(source))
                .containsExactly(new CollectCompletedEvent(source.getId(), articleIds(source)));
        assertThat(articleIds(source)).hasSize(2);
    }

    @Test
    void 새_글이_없으면_빈_목록으로_이벤트를_보낸다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willReturn(List.of(item("글A", "요약 A")));
        collectService.collect(source.getId(), TriggerType.SCHEDULED);

        collectService.collect(source.getId(), TriggerType.SCHEDULED);

        assertThat(completedEvents(source)).hasSize(2);
        assertThat(completedEvents(source).get(1).newArticleIds()).isEmpty();
    }

    @Test
    void 피드를_읽지_못해도_빈_목록으로_이벤트를_보낸다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willThrow(new BusinessException(ErrorCode.FEED_READ_FAILED_EXCEPTION));

        collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(completedEvents(source)).containsExactly(new CollectCompletedEvent(source.getId(), List.of()));
    }

    @Test
    void 글을_저장하다_중간에_실패하면_그_전에_저장한_글_id로_이벤트를_보낸다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString()))
                .willReturn(List.of(item("글A", "요약 A"), item("글B", "요약 B"), item("글C", "요약 C")));
        doThrow(new IllegalStateException("DB 연결 끊김"))
                .when(articleRepository)
                .save(argThat((Article article) -> article.getGuid().equals("글B")));

        CollectLog collectLog = collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLog.getStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(articleIds(source)).hasSize(1);
        assertThat(completedEvents(source))
                .containsExactly(new CollectCompletedEvent(source.getId(), articleIds(source)));
    }

    @Test
    void 이벤트를_받을_때_수집_기록은_이미_끝난_상태로_저장되어_있다() {
        Source source = saveSource(SourceFormat.RSS_2_0);
        given(rssReader.read(anyString())).willReturn(List.of(item("글A", "요약 A")));

        collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(collectLogStatusRecorder.statuses).containsEntry(source.getId(), "SUCCESS");
    }

    @Test
    void API_출처는_이벤트를_보내지_않는다() {
        Source source = saveSource(SourceFormat.API, 100, FakeApiCollector.KEY);
        fakeApiCollector.willReturn(1, new CollectResult(1, 0, 0));

        collectService.collect(source.getId(), TriggerType.MANUAL);

        assertThat(completedEvents(source)).isEmpty();
    }

    private Source saveSource(SourceFormat format) {
        return saveSource(format, null, null);
    }

    private Source saveSource(SourceFormat format, Integer dailyLimit, String collectorKey) {
        String url = "https://blog.example.com/" + UUID.randomUUID() + "/rss";
        Source source = sourceRepository.save(new Source(
                "테스트 출처 " + UUID.randomUUID(),
                null,
                url,
                format,
                SourceDomain.TECH_BLOG,
                "0 0 * * * *",
                dailyLimit,
                collectorKey,
                Source.DEFAULT_SUMMARY_MAX_LENGTH));
        sourceIds.add(source.getId());
        return source;
    }

    private static FeedItem item(String guid, String summary) {
        return new FeedItem(guid, guid + " 제목", summary, null, "https://blog.example.com/" + guid, PUBLISHED_AT);
    }

    private List<CollectCompletedEvent> completedEvents(Source source) {
        return applicationEvents.stream(CollectCompletedEvent.class)
                .filter(event -> event.sourceId().equals(source.getId()))
                .toList();
    }

    private List<Long> articleIds(Source source) {
        return jdbcTemplate.queryForList(
                "select id from article where source_id = ? order by id", Long.class, source.getId());
    }

    private int articleCount(Source source) {
        return jdbcTemplate.queryForObject(
                "select count(*) from article where source_id = ?", Integer.class, source.getId());
    }

    private int collectLogCount(Source source) {
        return jdbcTemplate.queryForObject(
                "select count(*) from collect_log where source_id = ?", Integer.class, source.getId());
    }

    private Integer savedCallCount(CollectLog collectLog) {
        return jdbcTemplate.queryForObject(
                "select call_count from collect_log where id = ?", Integer.class, collectLog.getId());
    }

    @TestConfiguration
    static class CollectLogStatusRecorderConfig {

        @Bean
        CollectLogStatusRecorder collectLogStatusRecorder(JdbcTemplate jdbcTemplate) {
            return new CollectLogStatusRecorder(jdbcTemplate);
        }
    }

    static class CollectLogStatusRecorder {

        private final JdbcTemplate jdbcTemplate;
        private final Map<Long, String> statuses = new ConcurrentHashMap<>();

        CollectLogStatusRecorder(JdbcTemplate jdbcTemplate) {
            this.jdbcTemplate = jdbcTemplate;
        }

        @EventListener
        void record(CollectCompletedEvent event) {
            statuses.put(
                    event.sourceId(),
                    jdbcTemplate.queryForObject(
                            "select status from collect_log where source_id = ? order by id desc limit 1",
                            String.class,
                            event.sourceId()));
        }
    }

    @TestConfiguration
    static class FakeApiCollectorConfig {

        @Bean
        FakeApiCollector fakeApiCollector(QuotaGuard quotaGuard) {
            return new FakeApiCollector(quotaGuard);
        }
    }

    // 정한 횟수만큼 실제 QuotaGuard로 호출 수를 올린 뒤 결과를 돌려주거나 예외를 던진다
    static class FakeApiCollector implements ApiCollector {

        static final String KEY = "TEST_API";

        private final QuotaGuard quotaGuard;
        private int callCount;
        private CollectResult result;
        private RuntimeException failure;
        private ApiCollectContext receivedContext;

        FakeApiCollector(QuotaGuard quotaGuard) {
            this.quotaGuard = quotaGuard;
        }

        void willReturn(int callCount, CollectResult result) {
            this.callCount = callCount;
            this.result = result;
            this.failure = null;
        }

        void willThrow(int callCount, RuntimeException failure) {
            this.callCount = callCount;
            this.result = null;
            this.failure = failure;
        }

        @Override
        public String collectorKey() {
            return KEY;
        }

        @Override
        public CollectResult collect(ApiCollectContext context) {
            receivedContext = context;
            for (int i = 0; i < callCount; i++) quotaGuard.tryAcquire(context);
            if (failure != null) throw failure;
            return result;
        }
    }
}
