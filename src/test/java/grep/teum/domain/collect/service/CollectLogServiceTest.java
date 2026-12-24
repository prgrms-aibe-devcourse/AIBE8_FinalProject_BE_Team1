package grep.teum.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.collect.dto.response.CollectLogResponse;
import grep.teum.domain.collect.dto.response.CollectStatusResponse;
import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.CollectStatus;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.domain.collect.enums.TriggerType;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class CollectLogServiceTest {

    private static final LocalDateTime STARTED_AT = LocalDateTime.of(2026, 12, 16, 6, 0);

    @Autowired
    private CollectLogService collectLogService;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private CollectLogRepository collectLogRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<Long> sourceIds = new ArrayList<>();

    @AfterEach
    void deleteData() {
        for (Long sourceId : sourceIds) {
            jdbcTemplate.update("delete from collect_log where source_id = ?", sourceId);
            jdbcTemplate.update("delete from source where id = ?", sourceId);
        }
    }

    @Test
    void 실패와_진행_중_기록을_빼고_가장_늦은_성공_기록의_시작_시각을_돌려준다() {
        // given
        Source source = saveSource();
        saveSuccessLog(source, STARTED_AT);
        saveSuccessLog(source, STARTED_AT.minusHours(12));
        saveFailedLog(source, STARTED_AT.plusHours(12));
        saveRunningLog(source, STARTED_AT.plusHours(24));

        // when
        Optional<LocalDateTime> startedAt = collectLogService.findLastSuccessStartedAt(source.getCollectorKey());

        // then
        assertThat(startedAt).contains(STARTED_AT);
    }

    @Test
    void 성공_기록이_없으면_빈_값을_돌려준다() {
        // given
        Source source = saveSource();
        saveFailedLog(source, STARTED_AT);

        // when
        Optional<LocalDateTime> startedAt = collectLogService.findLastSuccessStartedAt(source.getCollectorKey());

        // then
        assertThat(startedAt).isEmpty();
    }

    @Test
    void 없는_수집기_키이면_빈_값을_돌려준다() {
        // given
        String collectorKey = newCollectorKey();

        // when
        Optional<LocalDateTime> startedAt = collectLogService.findLastSuccessStartedAt(collectorKey);

        // then
        assertThat(startedAt).isEmpty();
    }

    @Test
    void 마지막_수집이_실패했어도_마지막_성공_시각을_함께_돌려준다() {
        // given
        Source source = saveSource();
        saveSuccessLog(source, STARTED_AT);
        saveFailedLog(source, STARTED_AT.plusHours(1));

        // when
        CollectStatusResponse response = findStatus(source);

        // then
        assertThat(response)
                .isEqualTo(new CollectStatusResponse(
                        source.getId(),
                        source.getName(),
                        SourceDomain.NEWS,
                        true,
                        CollectStatus.FAILED,
                        STARTED_AT.plusHours(1),
                        STARTED_AT.plusHours(1).plusMinutes(1),
                        "테스트 실패",
                        STARTED_AT));
    }

    @Test
    void 건너뛴_기록이_가장_늦어도_실제로_수집한_마지막_결과를_돌려준다() {
        // given
        Source source = saveSource();
        saveFailedLog(source, STARTED_AT);
        collectLogRepository.save(
                CollectLog.locked(source.getId(), TriggerType.SCHEDULED, "이미 수집 중인 출처입니다.", STARTED_AT.plusMinutes(5)));

        // when
        CollectStatusResponse response = findStatus(source);

        // then
        assertThat(response.lastStatus()).isEqualTo(CollectStatus.FAILED);
        assertThat(response.lastStartedAt()).isEqualTo(STARTED_AT);
        assertThat(response.lastErrorMessage()).isEqualTo("테스트 실패");
    }

    @Test
    void 수집한_적_없는_출처는_마지막_수집_값과_마지막_성공_시각이_null이다() {
        // given
        Source source = saveSource();

        // when
        CollectStatusResponse response = findStatus(source);

        // then
        assertThat(response)
                .isEqualTo(new CollectStatusResponse(
                        source.getId(), source.getName(), SourceDomain.NEWS, true, null, null, null, null, null));
    }

    @Test
    void 꺼진_출처도_수집_상태를_돌려준다() {
        // given
        Source source = saveSource();
        saveSuccessLog(source, STARTED_AT);
        source.changeEnabled(false);
        sourceRepository.saveAndFlush(source);

        // when
        CollectStatusResponse response = findStatus(source);

        // then
        assertThat(response.enabled()).isFalse();
        assertThat(response.lastStatus()).isEqualTo(CollectStatus.SUCCESS);
    }

    @Test
    void 출처를_id_순서로_돌려준다() {
        // given
        Source first = saveSource();
        Source second = saveSource();

        // when
        List<CollectStatusResponse> responses = collectLogService.getCollectStatuses();

        // then
        assertThat(responses)
                .extracting(CollectStatusResponse::sourceId)
                .containsSubsequence(first.getId(), second.getId());
    }

    @Test
    void 수집_기록을_시작_시각이_늦은_것부터_돌려준다() {
        // given
        Source source = saveSource();
        saveSuccessLog(source, STARTED_AT.plusHours(1));
        saveSuccessLog(source, STARTED_AT.plusHours(2));
        saveSuccessLog(source, STARTED_AT);

        // when
        List<CollectLogResponse> responses = collectLogService.getCollectLogs(source.getId());

        // then
        assertThat(responses)
                .extracting(CollectLogResponse::startedAt)
                .containsExactly(STARTED_AT.plusHours(2), STARTED_AT.plusHours(1), STARTED_AT);
    }

    @Test
    void 시작_시각이_같으면_나중에_저장한_수집_기록을_먼저_돌려준다() {
        // given
        Source source = saveSource();
        saveSuccessLog(source, STARTED_AT);
        saveFailedLog(source, STARTED_AT);
        saveRunningLog(source, STARTED_AT);

        // when
        List<CollectLogResponse> responses = collectLogService.getCollectLogs(source.getId());

        // then
        assertThat(responses)
                .extracting(CollectLogResponse::status)
                .containsExactly(CollectStatus.RUNNING, CollectStatus.FAILED, CollectStatus.SUCCESS);
    }

    @Test
    void 수집_기록이_21건이면_가장_오래된_기록을_빼고_20건을_돌려준다() {
        // given
        Source source = saveSource();
        for (int hour = 0; hour < 21; hour++) {
            saveSuccessLog(source, STARTED_AT.plusHours(hour));
        }

        // when
        List<CollectLogResponse> responses = collectLogService.getCollectLogs(source.getId());

        // then
        assertThat(responses)
                .hasSize(20)
                .extracting(CollectLogResponse::startedAt)
                .doesNotContain(STARTED_AT);
    }

    @Test
    void 다른_출처의_수집_기록은_돌려주지_않는다() {
        // given
        Source source = saveSource();
        Source other = saveSource();
        saveSuccessLog(source, STARTED_AT);
        saveFailedLog(other, STARTED_AT.plusHours(1));

        // when
        List<CollectLogResponse> responses = collectLogService.getCollectLogs(source.getId());

        // then
        assertThat(responses).extracting(CollectLogResponse::status).containsExactly(CollectStatus.SUCCESS);
    }

    @Test
    void 이미_수집_중이라_건너뛴_기록도_돌려준다() {
        // given
        Source source = saveSource();
        collectLogRepository.save(
                CollectLog.locked(source.getId(), TriggerType.SCHEDULED, "이미 수집 중인 출처입니다.", STARTED_AT));

        // when
        List<CollectLogResponse> responses = collectLogService.getCollectLogs(source.getId());

        // then
        assertThat(responses)
                .containsExactly(new CollectLogResponse(
                        CollectStatus.LOCKED,
                        TriggerType.SCHEDULED,
                        STARTED_AT,
                        STARTED_AT,
                        0,
                        0,
                        0,
                        null,
                        "이미 수집 중인 출처입니다."));
    }

    @Test
    void 수집한_적_없는_출처의_수집_기록은_빈_목록이다() {
        // given
        Source source = saveSource();

        // when
        List<CollectLogResponse> responses = collectLogService.getCollectLogs(source.getId());

        // then
        assertThat(responses).isEmpty();
    }

    @Test
    void 없는_출처의_수집_기록을_조회하면_예외가_난다() {
        // when & then
        assertThatThrownBy(() -> collectLogService.getCollectLogs(Long.MAX_VALUE))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION);
    }

    private CollectStatusResponse findStatus(Source source) {
        return collectLogService.getCollectStatuses().stream()
                .filter(response -> response.sourceId().equals(source.getId()))
                .findFirst()
                .orElseThrow();
    }

    private Source saveSource() {
        Source source = sourceRepository.save(new Source(
                "테스트 출처 " + UUID.randomUUID(),
                null,
                "https://news.example.com/" + UUID.randomUUID() + "/api",
                SourceFormat.API,
                SourceDomain.NEWS,
                "0 0 * * * *",
                null,
                newCollectorKey(),
                null));
        sourceIds.add(source.getId());
        return source;
    }

    private String newCollectorKey() {
        return "TEST_" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void saveSuccessLog(Source source, LocalDateTime startedAt) {
        CollectLog collectLog = new CollectLog(source.getId(), TriggerType.SCHEDULED, startedAt);
        collectLog.succeed(new CollectResult(0, 0, 0), startedAt.plusMinutes(1));
        collectLogRepository.save(collectLog);
    }

    private void saveFailedLog(Source source, LocalDateTime startedAt) {
        CollectLog collectLog = new CollectLog(source.getId(), TriggerType.SCHEDULED, startedAt);
        collectLog.fail("테스트 실패", startedAt.plusMinutes(1));
        collectLogRepository.save(collectLog);
    }

    private void saveRunningLog(Source source, LocalDateTime startedAt) {
        collectLogRepository.save(new CollectLog(source.getId(), TriggerType.SCHEDULED, startedAt));
    }
}
