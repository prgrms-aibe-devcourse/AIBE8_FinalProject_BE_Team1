package com.readme.domain.job.service;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.api.ApiCollector;
import com.readme.domain.collect.api.QuotaDecision;
import com.readme.domain.collect.api.QuotaGuard;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.job.dto.CollectedHnJobPosting;
import com.readme.domain.job.dto.HnJobPostingSaveResult;
import com.readme.domain.techfeed.dto.HnApiItem;
import com.readme.domain.techfeed.service.HackerNewsClient;
import com.readme.global.exception.BusinessException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Hacker News 채용 글을 받아 hn_job_posting에 저장하고, 번호 목록에서 빠진 글을 지운다. (채용공고 정책 POL-JOB-18, POL-JOB-21)
 * 이미 저장한 글은 상세를 다시 부르지 않는다. 번호 목록 요청이 실패하면 수집 실패로 올려 아무것도 지우지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HackerNewsJobCollector implements ApiCollector {

    private static final String COLLECTOR_KEY = "HACKER_NEWS_JOB";
    private static final String JOB_TYPE = "job";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final HackerNewsClient hackerNewsClient;
    private final QuotaGuard quotaGuard;
    private final HnJobPostingService hnJobPostingService;

    @Override
    public String collectorKey() {
        return COLLECTOR_KEY;
    }

    @Override
    public CollectResult collect(ApiCollectContext context) {
        if (!acquireQuota(context)) {
            return new CollectResult(0, 0, 0);
        }
        List<Long> listedHnIds = hackerNewsClient.getJobStoryIds(context.url());
        Set<Long> savedHnIds = hnJobPostingService.findSavedHnIds(listedHnIds);

        List<CollectedHnJobPosting> newPostings = new ArrayList<>();
        int skippedCount = 0;
        boolean quotaExhausted = false;
        for (Long hnId : listedHnIds) {
            if (savedHnIds.contains(hnId)) {
                continue;
            }
            if (!acquireQuota(context)) {
                quotaExhausted = true;
                break;
            }
            Optional<CollectedHnJobPosting> posting = requestItem(context, hnId)
                    .filter(HackerNewsJobCollector::isCollectable)
                    .map(HackerNewsJobCollector::toCollectedPosting);
            if (posting.isPresent()) {
                newPostings.add(posting.get());
            } else {
                skippedCount++;
            }
        }

        HnJobPostingSaveResult saveResult = hnJobPostingService.createPostings(newPostings);
        // 한도에 걸린 수집은 다음 수집에서 마저 받으므로 이번에는 지우지 않는다
        if (!quotaExhausted) {
            int deletedCount = hnJobPostingService.deleteUnlistedPostings(listedHnIds);
            log.info("Hacker News 채용 글 목록에서 빠진 글 {}개를 지웠다: sourceId={}", deletedCount, context.sourceId());
        }
        int duplicateCount = savedHnIds.size() + saveResult.duplicateCount();
        return new CollectResult(saveResult.savedCount(), duplicateCount, skippedCount);
    }

    private static boolean isCollectable(HnApiItem item) {
        return JOB_TYPE.equals(item.type())
                && !Boolean.TRUE.equals(item.deleted())
                && !Boolean.TRUE.equals(item.dead())
                && item.title() != null
                && item.time() != null;
    }

    private static CollectedHnJobPosting toCollectedPosting(HnApiItem item) {
        LocalDateTime postedAt = LocalDateTime.ofInstant(Instant.ofEpochSecond(item.time()), SEOUL);
        return new CollectedHnJobPosting(item.id(), item.title(), item.url(), postedAt);
    }

    // 글 하나의 상세 요청이 실패하면 그 글만 건너뛴다. 실패 원인은 HackerNewsClient가 로그로 남긴다
    private Optional<HnApiItem> requestItem(ApiCollectContext context, Long hnId) {
        try {
            return hackerNewsClient.findItem(context.url(), hnId);
        } catch (BusinessException e) {
            return Optional.empty();
        }
    }

    private boolean acquireQuota(ApiCollectContext context) {
        QuotaDecision decision = quotaGuard.tryAcquire(context);
        if (!decision.allowed()) {
            log.info(
                    "Hacker News 채용 글 호출 한도에 걸려 수집을 멈춘다: sourceId={}, {}, 풀리는 시각 {}",
                    context.sourceId(),
                    decision.status(),
                    decision.resetAt());
        }
        return decision.allowed();
    }
}
