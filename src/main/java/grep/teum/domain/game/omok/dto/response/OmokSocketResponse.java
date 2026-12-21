package grep.teum.domain.game.omok.dto.response;

import grep.teum.domain.game.omok.enums.Stone;
import java.time.Instant;

// 오목 소켓 매칭 응답. deadline은 흑의 첫 수 마감이다. 판을 만든 시각부터 센다
public record OmokSocketResponse(String type, String gameId, Stone stone, Instant deadline) {}
