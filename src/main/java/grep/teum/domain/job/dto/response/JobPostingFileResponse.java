package grep.teum.domain.job.dto.response;

import grep.teum.domain.job.enums.JobCareer;
import grep.teum.domain.job.enums.JobCategory;
import java.util.List;

public record JobPostingFileResponse(JobCategory category, JobCareer career, List<JobRegionResponse> regions) {}
