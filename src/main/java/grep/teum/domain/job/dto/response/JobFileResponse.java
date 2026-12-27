package grep.teum.domain.job.dto.response;

import grep.teum.domain.job.enums.JobCategory;

public record JobFileResponse(JobCategory category, String name) {}
