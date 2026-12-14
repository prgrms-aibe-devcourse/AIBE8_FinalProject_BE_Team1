package com.readme.domain.job.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 공고를 나누는 직군. 직군마다 폴더 하나가 된다. (채용공고 정책 POL-JOB-09)
 */
@Getter
@RequiredArgsConstructor
public enum JobCategory {
    BACKEND("백엔드", "backend"),
    FRONTEND("프론트엔드", "frontend"),
    CLOUD("클라우드", "cloud"),
    DEVOPS("DevOps", "devops");

    private final String label;
    private final String folderName;
}
