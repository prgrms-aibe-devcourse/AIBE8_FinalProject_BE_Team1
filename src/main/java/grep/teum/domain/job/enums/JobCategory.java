package grep.teum.domain.job.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 공고를 나누는 직무. 직무마다 파일 하나가 된다.
 */
@Getter
@RequiredArgsConstructor
public enum JobCategory {
    BACKEND("백엔드", "backend", JobGroup.DEVELOPMENT),
    FRONTEND("프론트엔드", "frontend", JobGroup.DEVELOPMENT),
    MOBILE("모바일", "mobile", JobGroup.DEVELOPMENT),
    DATA_AI("데이터·AI", "data-ai", JobGroup.DEVELOPMENT),
    INFRA_SECURITY("인프라·보안", "infra-security", JobGroup.DEVELOPMENT),
    PRODUCT("기획·PM", "product", JobGroup.OTHER),
    DESIGN("디자인", "design", JobGroup.OTHER),
    MARKETING("마케팅", "marketing", JobGroup.OTHER),
    SALES("영업", "sales", JobGroup.OTHER),
    MANAGEMENT("경영지원", "management", JobGroup.OTHER);

    private final String label;
    private final String fileName;
    private final JobGroup group;
}
