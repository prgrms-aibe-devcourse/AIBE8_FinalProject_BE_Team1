package grep.teum.domain.game.omok.dto.response;

import java.time.Instant;

// 오목 소켓 초대 응답. type이 INVITED면 받은 초대, INVITE_SENT면 보낸 초대다. 친구는 그 초대의 상대다
public record OmokSocketInviteResponse(String type, Long friendId, String friendNickname, Instant expiresAt) {}
