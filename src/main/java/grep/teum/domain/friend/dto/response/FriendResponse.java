package grep.teum.domain.friend.dto.response;

// 내 친구. memberId는 친구를 지울 때 쓴다
public record FriendResponse(Long memberId, String nickname) {}
