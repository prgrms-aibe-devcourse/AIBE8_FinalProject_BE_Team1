package grep.teum.domain.job.dto.response;

import grep.teum.domain.job.enums.JobCareer;

public record JobFileResponse(JobCareer career, String name) {}
