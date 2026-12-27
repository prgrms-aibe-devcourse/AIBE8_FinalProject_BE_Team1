package grep.teum.domain.job.dto.response;

import grep.teum.domain.job.enums.JobCategory;

// fileName에는 확장자가 없다. 확장자는 화면이 붙인다
public record JobFileResponse(JobCategory category, String name, String fileName) {}
