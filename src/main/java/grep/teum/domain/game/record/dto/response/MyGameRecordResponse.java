package grep.teum.domain.game.record.dto.response;

import grep.teum.domain.game.record.enums.GameResult;
import java.time.LocalDateTime;
import java.util.List;

// 내 전적과 최근 대국 (최근 것부터)
public record MyGameRecordResponse(GamePlayerResponse me, List<RecentGame> recentGames) {

    // 탈퇴한 상대면 opponentNickname이 null. endedAt은 판이 끝난 시각
    public record RecentGame(
            String gameId, String opponentNickname, GameResult result, int moveCount, LocalDateTime endedAt) {}
}
