package grep.teum.domain.game.record.dto.response;

import java.util.List;

// 오목 랭킹 한 쪽. hasNext면 다음 쪽(page + 1)이 있다
public record OmokRankingResponse(List<Ranker> rankers, boolean hasNext) {

    // 탈퇴한 회원이면 nickname이 null. winRate는 승 ÷ (승+패+무)를 백분율로, 소수 첫째 자리까지
    public record Ranker(long rank, String nickname, int wins, int losses, int draws, double winRate) {}
}
