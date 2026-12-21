package grep.teum.domain.game.record.mapper;

import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.entity.GameRecord;
import grep.teum.domain.game.record.enums.GameResult;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class GameRecordMapper {

    // 그 회원 입장에서 본 한 판. 상대 닉네임은 nicknames에서 찾고, 없으면(탈퇴) null
    public RecentGame toRecentGame(GameRecord record, Long memberId, Map<Long, String> nicknames) {
        return new RecentGame(
                record.getGameId(),
                nicknames.get(record.opponentOf(memberId)),
                toResult(record, memberId),
                record.getMoveCount(),
                record.getCreatedAt());
    }

    private GameResult toResult(GameRecord record, Long memberId) {
        if (record.isDraw()) {
            return GameResult.DRAW;
        }
        return record.isWonBy(memberId) ? GameResult.WIN : GameResult.LOSS;
    }
}
