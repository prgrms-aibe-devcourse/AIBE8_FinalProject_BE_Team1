package com.readme.domain.job.mapper;

import com.readme.domain.job.dto.response.JobPostingResponse;
import com.readme.domain.job.entity.JobPosting;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface JobPostingMapper {

    @Mapping(target = "company", source = "companyName")
    @Mapping(target = "link", source = "url")
    JobPostingResponse toResponse(JobPosting jobPosting);
}
