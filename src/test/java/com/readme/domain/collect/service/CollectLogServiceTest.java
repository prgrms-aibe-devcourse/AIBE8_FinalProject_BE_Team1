package com.readme.domain.collect.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.collect.entity.CollectLog;
import com.readme.domain.collect.entity.Source;
import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.enums.SourceFormat;
import com.readme.domain.collect.enums.TriggerType;
import com.readme.domain.collect.repository.CollectLogRepository;
import com.readme.domain.collect.repository.SourceRepository;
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
