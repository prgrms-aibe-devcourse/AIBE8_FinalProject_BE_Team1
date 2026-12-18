package com.readme.domain.job.dto.response;

import java.util.List;

public record JobRegionResponse(String region, List<JobPostingResponse> postings) {}
