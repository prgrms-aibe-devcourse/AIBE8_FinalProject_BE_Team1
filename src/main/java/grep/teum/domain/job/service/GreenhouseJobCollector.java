package grep.teum.domain.job.service;

import grep.teum.domain.collect.api.ApiCollectContext;
import grep.teum.domain.collect.api.ApiCollector;
import grep.teum.domain.collect.api.QuotaDecision;
import grep.teum.domain.collect.api.QuotaGuard;
import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.job.dto.CollectedJobPosting;
import grep.teum.domain.job.dto.GreenhouseJobListResponse.Job;
import grep.teum.domain.job.dto.JobPostingSaveResult;
import grep.teum.domain.job.mapper.GreenhouseJobMapper;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 설정에 적은 회사들의 채용 페이지(Greenhouse)에서 한국 공고를 받아 저장하고, 내려간 공고를 지운다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(GreenhouseProperties.class)
public class GreenhouseJobCollector implements ApiCollector {

    private static final String COLLECTOR_KEY = "GREENHOUSE";

    private final GreenhouseClient greenhouseClient;
    private final GreenhouseJobMapper greenhouseJobMapper;
    private final GreenhouseProperties greenhouseProperties;
    private final QuotaGuard quotaGuard;
    private final JobPostingService jobPostingService;

    @Override
    public String collectorKey() {
        return COLLECTOR_KEY;
    }

    /**
     * 한 회사가 실패해도 나머지 회사는 저장한다. 모든 회사가 실패하면 수집 실패로 올린다.
     * 공고를 받지 못한 회사는 내려간 공고를 알 수 없으므로 지우지 않는다.
     */
    @Override
    public CollectResult collect(ApiCollectContext context) {
        Map<String, String> companies = greenhouseProperties.companies();
        List<CollectedJobPosting> postings = new ArrayList<>();
        Set<String> missedCompanies = new HashSet<>();
        int failedCount = 0;
        int koreanJobCount = 0;

        for (Map.Entry<String, String> company : companies.entrySet()) {
            String companyName = company.getValue();
            QuotaDecision decision = quotaGuard.tryAcquire(context);
            if (!decision.allowed()) {
                log.info("Greenhouse 호출 한도 도달: company={} resetAt={}", companyName, decision.resetAt());
                missedCompanies.add(companyName);
                continue;
            }
            List<Job> jobs;
            try {
                jobs = greenhouseClient.getJobs(context.url(), company.getKey());
            } catch (BusinessException e) {
                // 원인은 GreenhouseClient가 로그로 남긴다
                failedCount++;
                missedCompanies.add(companyName);
                continue;
            }
            if (jobs.isEmpty()) {
                log.warn("Greenhouse 공고가 0개라 기존 공고를 지우지 않음: company={}", companyName);
                missedCompanies.add(companyName);
                continue;
            }
            List<Job> koreanJobs =
                    jobs.stream().filter(greenhouseJobMapper::isInKorea).toList();
            koreanJobCount += koreanJobs.size();
            koreanJobs.stream()
                    .map(job -> greenhouseJobMapper.toCollected(companyName, job))
                    .flatMap(Optional::stream)
                    .forEach(postings::add);
        }
        if (failedCount > 0 && failedCount == companies.size()) {
            throw new BusinessException(ErrorCode.GREENHOUSE_API_CALL_FAILED_EXCEPTION);
        }

        JobPostingSaveResult result = jobPostingService.createOrUpdatePostings(context.sourceId(), postings);
        int deletedCount = jobPostingService.deleteMissingPostings(
                context.sourceId(),
                postings.stream().map(CollectedJobPosting::externalId).toList(),
                missedCompanies);
        log.info("Greenhouse에서 내려간 공고 {}개를 지웠다. 받지 못한 회사={}", deletedCount, missedCompanies);
        return new CollectResult(
                result.savedCount(), result.updatedCount() + result.duplicateCount(), koreanJobCount - postings.size());
    }
}
