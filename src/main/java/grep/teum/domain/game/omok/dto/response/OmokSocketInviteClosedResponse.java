package grep.teum.domain.game.omok.dto.response;

import grep.teum.domain.game.omok.enums.OmokInviteCloseReason;

// 오목 소켓 초대 사라짐 응답. 초대가 판이 되지 못했을 때 두 사람에게 보낸다. friendId는 그 초대의 상대다
public record OmokSocketInviteClosedResponse(String type, Long friendId, OmokInviteCloseReason reason) {}
