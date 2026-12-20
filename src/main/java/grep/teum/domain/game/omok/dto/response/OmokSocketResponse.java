package grep.teum.domain.game.omok.dto.response;

import grep.teum.domain.game.omok.enums.Stone;

// 오목 소켓 응답
public record OmokSocketResponse(String type, String gameId, Stone stone) {}
