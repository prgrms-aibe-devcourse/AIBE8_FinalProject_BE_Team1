package grep.teum.domain.job.dto.response;

import grep.teum.domain.job.enums.JobCategory;
import java.util.List;

public record JobPostingFileResponse(JobCategory category, List<JobRegionResponse> regions) {}
