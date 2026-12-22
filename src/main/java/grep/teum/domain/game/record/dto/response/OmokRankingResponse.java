package grep.teum.domain.game.record.dto.response;

import grep.teum.domain.game.record.enums.OmokTier;
import java.util.List;

// 오목 랭킹 한 쪽. hasNext면 다음 쪽(page + 1)이 있다
public record OmokRankingResponse(List<Ranker> rankers, boolean hasNext) {

    // winRate는 승 ÷ (승+패+무)를 백분율로, 소수 첫째 자리까지. winStreak은 지금 연승
    public record Ranker(
            long rank,
            String nickname,
            int score,
            OmokTier tier,
            int wins,
            int losses,
            int draws,
            double winRate,
            int winStreak) {}
}
