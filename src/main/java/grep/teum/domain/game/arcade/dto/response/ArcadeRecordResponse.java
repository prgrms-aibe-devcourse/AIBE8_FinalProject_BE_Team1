package grep.teum.domain.game.arcade.dto.response;

import grep.teum.domain.game.arcade.enums.ArcadeGame;
import java.time.LocalDateTime;

// 게임 한 종류의 내 기록. 끝낸 판이 없으면 playCount가 0이고 best로 시작하는 값은 모두 null
public record ArcadeRecordResponse(
        ArcadeGame game,
        int maxScore,
        int playCount,
        Integer bestScore,
        Long bestElapsedMs,
        LocalDateTime bestPlayedAt) {}
