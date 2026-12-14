package com.readme.domain.job.dto.response;

import com.readme.domain.job.entity.JobCategory;
import com.readme.domain.job.enums.JobCareer;
import java.util.List;

public record JobPostingFileResponse(JobCategory category, JobCareer career, List<JobRegionResponse> regions) {}
