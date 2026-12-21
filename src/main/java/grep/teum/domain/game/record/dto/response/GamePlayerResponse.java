package grep.teum.domain.game.record.dto.response;

// 대국자 한 사람의 닉네임과 전적. 탈퇴한 회원이면 nickname이 null
public record GamePlayerResponse(String nickname, long wins, long losses, long draws) {}
