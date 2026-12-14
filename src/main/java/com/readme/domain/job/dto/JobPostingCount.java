package com.readme.domain.job.dto;

import com.readme.domain.job.entity.ExperienceLevel;
import com.readme.domain.job.entity.JobCategory;

// JPQL count()는 long을 돌려주므로 count는 long이어야 생성자 표현식(select new)이 맞는다
public record JobPostingCount(JobCategory category, ExperienceLevel experienceLevel, long count) {}
