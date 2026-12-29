package grep.teum.domain.job.dto;

import grep.teum.domain.job.enums.ExperienceLevel;
import grep.teum.domain.job.enums.JobCategory;
import grep.teum.domain.job.enums.JobRegion;
import grep.teum.domain.job.enums.JobStack;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * 수집기가 출처 응답을 정리해 넘기는 공고 하나. deadline이 null이면 상시채용이다.
 */
public record CollectedJobPosting(
        String externalId,
        String companyName,
        String title,
        ExperienceLevel experienceLevel,
        LocalDateTime deadline,
        String url,
        Set<JobCategory> categories,
        Set<JobRegion> regions,
        Set<JobStack> stacks) {}
