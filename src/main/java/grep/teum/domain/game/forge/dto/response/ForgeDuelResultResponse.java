package grep.teum.domain.game.forge.dto.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * 결투를 마친 결과. gold는 보상을 받은 뒤 가진 골드, remainingDuels는 오늘 더 신청할 수 있는 결투 수.
 *
 * <p>rounds는 치고받은 순서대로의 타격이고, 평균이 duel의 점수다. 저장하지 않으므로 결투 직후에만 준다.
 */
public record ForgeDuelResultResponse(ForgeDuelResponse duel, List<DuelRound> rounds, long gold, int remainingDuels) {

    // 한 합에서 내가 준 타격과 상대가 준 타격 (전투력 × 운, 소수점 둘째 자리까지)
    public record DuelRound(BigDecimal myHit, BigDecimal opponentHit) {}
}
