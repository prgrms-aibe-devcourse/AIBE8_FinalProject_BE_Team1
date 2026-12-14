package com.readme.domain.job.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 파일 안의 지역 구역. 근무지 값이 없거나 목록에 없는 지역은 ETC다. (채용공고 정책 POL-JOB-08)
 */
@Getter
@RequiredArgsConstructor
public enum JobRegion {
    SEOUL("서울"),
    GYEONGGI("경기"),
    INCHEON("인천"),
    BUSAN("부산"),
    DAEJEON("대전"),
    REMOTE("원격"),
    ETC("기타");

    private final String label;
}
