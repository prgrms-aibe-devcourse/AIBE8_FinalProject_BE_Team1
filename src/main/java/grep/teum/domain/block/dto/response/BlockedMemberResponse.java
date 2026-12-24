package grep.teum.domain.block.dto.response;

// 내가 차단한 회원. memberId는 차단을 풀 때 쓴다
public record BlockedMemberResponse(Long memberId, String nickname) {}
