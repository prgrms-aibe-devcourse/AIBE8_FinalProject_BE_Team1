package grep.teum.domain.game.arcade.dto.request;

import grep.teum.domain.game.arcade.enums.ArcadeGame;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;

// 끝낸 판 하나. 점수가 그 게임의 최고 점수(ArcadeGame.maxScore)를 넘는지는 게임마다 달라서 서비스가 본다
@Getter
public class ArcadeRecordRequest {

    @NotNull(message = "게임을 입력해 주세요.")
    private ArcadeGame game;

    @NotNull(message = "점수를 입력해 주세요.")
    @PositiveOrZero(message = "점수는 0 이상으로 입력해 주세요.")
    private Integer score;

    @NotNull(message = "걸린 시간을 입력해 주세요.")
    @Positive(message = "걸린 시간은 1ms 이상으로 입력해 주세요.")
    private Long elapsedMs;
}
