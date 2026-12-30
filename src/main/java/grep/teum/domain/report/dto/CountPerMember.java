package grep.teum.domain.report.dto;

// 회원 한 명이 받은 제재 수. 하나도 없는 회원은 결과에 나오지 않는다
public record CountPerMember(Long memberId, long count) {}
