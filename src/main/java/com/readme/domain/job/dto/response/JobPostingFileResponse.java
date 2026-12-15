package com.readme.domain.job.dto.response;

import com.readme.domain.job.enums.JobCareer;
import com.readme.domain.job.enums.JobCategory;
import java.util.List;

public record JobPostingFileResponse(JobCategory category, JobCareer career, List<JobRegionResponse> regions) {}
