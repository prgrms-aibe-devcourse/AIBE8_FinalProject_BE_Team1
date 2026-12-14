package com.readme.domain.job.dto.response;

import com.readme.domain.job.enums.JobCareer;

public record JobFileResponse(JobCareer career, String name, long count) {
}
