package grep.teum.domain.member.dto;

import java.util.List;

// 탈퇴한 지 2주가 지나 개인정보를 비운 회원들. 다른 도메인이 이 회원들의 데이터를 지울 때 듣는다
public record MembersClearedEvent(List<Long> memberIds) {}
