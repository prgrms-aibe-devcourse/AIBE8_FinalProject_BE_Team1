package com.readme.domain.job.mapper;

import com.readme.domain.job.dto.response.JobPostingResponse;
import com.readme.domain.job.entity.JobPosting;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Mapper(componentModel = "spring")
public class JobPostingMapper {

    public JobPostingResponse toResponse(JobPosting jobPosting) {
        return new JobPostingResponse(
                jobPosting.getId(),
                jobPosting.getCompanyName(),
                jobPosting.getTitle(),
                jobPosting.getDeadline() == null ? null : jobPosting.getDeadline().toLocalDate(),
                jobPosting.getUrl());
    }
}
