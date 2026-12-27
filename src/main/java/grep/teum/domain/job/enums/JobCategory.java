package grep.teum.domain.job.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 공고를 나누는 직무. 직무마다 파일 하나가 된다.
 */
@Getter
@RequiredArgsConstructor
public enum JobCategory {
    BACKEND("백엔드", JobGroup.DEVELOPMENT),
    FRONTEND("프론트엔드", JobGroup.DEVELOPMENT),
    MOBILE("모바일", JobGroup.DEVELOPMENT),
    DATA_AI("데이터·AI", JobGroup.DEVELOPMENT),
    INFRA_SECURITY("인프라·보안", JobGroup.DEVELOPMENT),
    PRODUCT("기획·PM", JobGroup.OTHER),
    DESIGN("디자인", JobGroup.OTHER),
    MARKETING("마케팅", JobGroup.OTHER),
    SALES("영업", JobGroup.OTHER),
    MANAGEMENT("경영지원", JobGroup.OTHER);

    private final String label;
    private final JobGroup group;
}
