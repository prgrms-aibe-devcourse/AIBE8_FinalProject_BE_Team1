package grep.teum.domain.game.omok.dto;

import java.time.Instant;

/**
 * 친구 대국 초대 하나. 두 사람에게 상대 닉네임을 보여 줄 수 있게 닉네임도 담는다.
 */
public record OmokInvite(
        Long inviterId, String inviterNickname, Long inviteeId, String inviteeNickname, Instant expiresAt) {

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isSentBy(Long memberId) {
        return inviterId.equals(memberId);
    }

    public boolean has(Long memberId) {
        return inviterId.equals(memberId) || inviteeId.equals(memberId);
    }
}
