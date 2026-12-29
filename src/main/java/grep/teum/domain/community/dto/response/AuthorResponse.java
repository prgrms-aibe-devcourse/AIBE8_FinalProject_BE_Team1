package grep.teum.domain.community.dto.response;

// 탈퇴한 회원은 memberId가 null이고 nickname이 "탈퇴한 사용자"다
public record AuthorResponse(Long memberId, String nickname) {}
