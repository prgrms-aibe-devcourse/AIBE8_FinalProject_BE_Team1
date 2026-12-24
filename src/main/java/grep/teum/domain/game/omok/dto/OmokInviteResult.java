package grep.teum.domain.game.omok.dto;

/**
 * 초대한 결과. 보통은 초대(invite)만 있다. 상대도 나를 초대해 둔 상태였으면 바로 만든 판(match)만 있다. 없는 쪽은 null
 */
public record OmokInviteResult(OmokInvite invite, OmokMatchResult match) {}
