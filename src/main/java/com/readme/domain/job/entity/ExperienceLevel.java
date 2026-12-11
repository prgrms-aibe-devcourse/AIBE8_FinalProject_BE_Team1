package com.readme.domain.job.entity;

/**
 * 공고의 경력 조건. ANY(무관, 신입·경력)는 신입 파일과 경력 파일에 모두 보인다. (채용공고 정책 POL-JOB-07)
 */
public enum ExperienceLevel {
    NEW,
    EXPERIENCED,
    ANY
}
