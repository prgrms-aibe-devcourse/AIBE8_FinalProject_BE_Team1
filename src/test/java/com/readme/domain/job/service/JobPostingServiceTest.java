package com.readme.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.job.dto.CollectedJobPosting;
import com.readme.domain.job.dto.JobPostingSaveResult;
import com.readme.domain.job.entity.ExperienceLevel;
import com.readme.domain.job.entity.JobCategory;
import com.readme.domain.job.entity.JobPosting;
import com.readme.domain.job.entity.JobRegion;
import com.readme.domain.job.repository.JobPostingRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class JobPostingServiceTest {

    private static final Long SARAMIN_SOURCE_ID = 9001L;
    private static final Long OTHER_SOURCE_ID = 9002L;
    private static final LocalDateTime DEADLINE = LocalDateTime.of(2026, 12, 31, 23, 59, 59);

    @Autowired
    private JobPostingService jobPostingService;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 새_공고를_저장하면_필드와_직군_지역이_저장된다() {
        JobPostingSaveResult result = jobPostingService.createOrUpdatePostings(
                SARAMIN_SOURCE_ID,
                List.of(posting(
                        "job-1", DEADLINE, Set.of(JobCategory.BACKEND, JobCategory.CLOUD), Set.of(JobRegion.SEOUL))));
        flushAndClear();

        assertThat(result).isEqualTo(new JobPostingSaveResult(1, 0, 0));
        JobPosting saved = getPosting(SARAMIN_SOURCE_ID, "job-1");
        assertThat(saved.getCompanyName()).isEqualTo("회사 job-1");
        assertThat(saved.getTitle()).isEqualTo("백엔드 개발자 job-1");
        assertThat(saved.getExperienceLevel()).isEqualTo(ExperienceLevel.NEW);
        assertThat(saved.getDeadline()).isEqualTo(DEADLINE);
        assertThat(saved.getUrl()).isEqualTo("https://www.saramin.co.kr/job-1");
        assertThat(saved.getLastSeenAt()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getCategoryValues()).containsExactlyInAnyOrder(JobCategory.BACKEND, JobCategory.CLOUD);
        assertThat(saved.getRegionValues()).containsExactly(JobRegion.SEOUL);
    }

    @Test
    void 마감일이_없는_공고는_상시채용으로_저장된다() {
        jobPostingService.createOrUpdatePostings(SARAMIN_SOURCE_ID, List.of(posting("job-2", null)));
        flushAndClear();

        assertThat(getPosting(SARAMIN_SOURCE_ID, "job-2").getDeadline()).isNull();
    }

    @Test
    void 같은_공고_번호의_마감일이_바뀌면_새로_저장하지_않고_갱신으로_센다() {
        jobPostingService.createOrUpdatePostings(SARAMIN_SOURCE_ID, List.of(posting("job-3", DEADLINE)));
        flushAndClear();

        LocalDateTime extendedDeadline = DEADLINE.plusDays(7);
        JobPostingSaveResult result = jobPostingService.createOrUpdatePostings(
                SARAMIN_SOURCE_ID, List.of(posting("job-3", extendedDeadline)));
        flushAndClear();

        assertThat(result).isEqualTo(new JobPostingSaveResult(0, 1, 0));
        assertThat(getPosting(SARAMIN_SOURCE_ID, "job-3").getDeadline()).isEqualTo(extendedDeadline);
        assertThat(countPostings(SARAMIN_SOURCE_ID, "job-3")).isEqualTo(1);
    }

    @Test
    void 직군과_지역이_바뀌면_새_목록으로_바뀐다() {
        jobPostingService.createOrUpdatePostings(
                SARAMIN_SOURCE_ID,
                List.of(posting(
                        "job-4", DEADLINE, Set.of(JobCategory.BACKEND), Set.of(JobRegion.SEOUL, JobRegion.GYEONGGI))));
        flushAndClear();

        // BACKEND는 남고 CLOUD가 더해진다. 남는 값이 있어도 유니크 제약에 걸리지 않아야 한다
        JobPostingSaveResult result = jobPostingService.createOrUpdatePostings(
                SARAMIN_SOURCE_ID,
                List.of(posting(
                        "job-4", DEADLINE, Set.of(JobCategory.BACKEND, JobCategory.CLOUD), Set.of(JobRegion.BUSAN))));
        flushAndClear();

        assertThat(result).isEqualTo(new JobPostingSaveResult(0, 1, 0));
        JobPosting updated = getPosting(SARAMIN_SOURCE_ID, "job-4");
        assertThat(updated.getCategoryValues()).containsExactlyInAnyOrder(JobCategory.BACKEND, JobCategory.CLOUD);
        assertThat(updated.getRegionValues()).containsExactly(JobRegion.BUSAN);
    }

    @Test
    void 바뀐_것이_없으면_중복으로_세고_마지막으로_나온_시각만_바뀐다() {
        jobPostingService.createOrUpdatePostings(SARAMIN_SOURCE_ID, List.of(posting("job-5", DEADLINE)));
        flushAndClear();
        LocalDateTime firstSeenAt = getPosting(SARAMIN_SOURCE_ID, "job-5").getLastSeenAt();
        flushAndClear();

        JobPostingSaveResult result =
                jobPostingService.createOrUpdatePostings(SARAMIN_SOURCE_ID, List.of(posting("job-5", DEADLINE)));
        flushAndClear();

        assertThat(result).isEqualTo(new JobPostingSaveResult(0, 0, 1));
        assertThat(getPosting(SARAMIN_SOURCE_ID, "job-5").getLastSeenAt()).isAfterOrEqualTo(firstSeenAt);
    }

    @Test
    void 한_목록_안의_같은_번호는_첫_번째만_저장한다() {
        LocalDateTime laterDeadline = DEADLINE.plusDays(1);
        JobPostingSaveResult result = jobPostingService.createOrUpdatePostings(
                SARAMIN_SOURCE_ID, List.of(posting("job-6", DEADLINE), posting("job-6", laterDeadline)));
        flushAndClear();

        assertThat(result).isEqualTo(new JobPostingSaveResult(1, 0, 1));
        assertThat(getPosting(SARAMIN_SOURCE_ID, "job-6").getDeadline()).isEqualTo(DEADLINE);
    }

    @Test
    void 출처가_다르면_같은_공고_번호도_따로_저장한다() {
        jobPostingService.createOrUpdatePostings(SARAMIN_SOURCE_ID, List.of(posting("job-7", DEADLINE)));
        JobPostingSaveResult result =
                jobPostingService.createOrUpdatePostings(OTHER_SOURCE_ID, List.of(posting("job-7", DEADLINE)));
        flushAndClear();

        assertThat(result).isEqualTo(new JobPostingSaveResult(1, 0, 0));
        assertThat(countPostings(SARAMIN_SOURCE_ID, "job-7")).isEqualTo(1);
        assertThat(countPostings(OTHER_SOURCE_ID, "job-7")).isEqualTo(1);
    }

    @Test
    void 빈_목록이면_아무것도_저장하지_않는다() {
        JobPostingSaveResult result = jobPostingService.createOrUpdatePostings(SARAMIN_SOURCE_ID, List.of());

        assertThat(result).isEqualTo(new JobPostingSaveResult(0, 0, 0));
    }

    @Test
    void 같은_출처와_공고_번호를_두_번_넣으면_유니크_제약에_막힌다() {
        LocalDateTime seenAt = LocalDateTime.now();
        jobPostingRepository.saveAndFlush(new JobPosting(SARAMIN_SOURCE_ID, posting("job-8", DEADLINE), seenAt));

        assertThatThrownBy(() -> jobPostingRepository.saveAndFlush(
                        new JobPosting(SARAMIN_SOURCE_ID, posting("job-8", DEADLINE), seenAt)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private CollectedJobPosting posting(String externalId, LocalDateTime deadline) {
        return posting(externalId, deadline, Set.of(JobCategory.BACKEND), Set.of(JobRegion.SEOUL));
    }

    private CollectedJobPosting posting(
            String externalId, LocalDateTime deadline, Set<JobCategory> categories, Set<JobRegion> regions) {
        return new CollectedJobPosting(
                externalId,
                "회사 " + externalId,
                "백엔드 개발자 " + externalId,
                ExperienceLevel.NEW,
                deadline,
                "https://www.saramin.co.kr/" + externalId,
                categories,
                regions);
    }

    private JobPosting getPosting(Long sourceId, String externalId) {
        return jobPostingRepository
                .findAllBySourceIdAndExternalIdIn(sourceId, List.of(externalId))
                .getFirst();
    }

    private int countPostings(Long sourceId, String externalId) {
        return jobPostingRepository
                .findAllBySourceIdAndExternalIdIn(sourceId, List.of(externalId))
                .size();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
