package grep.teum.domain.game.omok.dto.response;

import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import java.time.Instant;

// 오목 소켓 매칭 응답. deadline은 흑의 첫 수 마감이다. 판을 만든 시각부터 센다.
// black, white는 두 대국자의 닉네임과 전적 (이 판을 두기 전 기준)
public record OmokSocketResponse(
        String type,
        String gameId,
        Stone stone,
        Instant deadline,
        GamePlayerResponse black,
        GamePlayerResponse white) {}
