package grep.teum.domain.game.arcade.mapper;

import grep.teum.domain.game.arcade.dto.response.ArcadeRecordResponse;
import grep.teum.domain.game.arcade.entity.ArcadeRecord;
import grep.teum.domain.game.arcade.enums.ArcadeGame;
import org.springframework.stereotype.Component;

@Component
public class ArcadeRecordMapper {

    public ArcadeRecordResponse toResponse(ArcadeRecord record) {
        ArcadeGame game = record.getGame();
        return new ArcadeRecordResponse(
                game,
                game.getMaxScore(),
                record.getPlayCount(),
                record.getBestScore(),
                record.getBestElapsedMs(),
                record.getBestPlayedAt());
    }

    // 아직 끝낸 판이 없는 게임
    public ArcadeRecordResponse toEmptyResponse(ArcadeGame game) {
        return new ArcadeRecordResponse(game, game.getMaxScore(), 0, null, null, null);
    }
}
