package grep.teum.domain.game.record.entity;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.game.record.enums.GameResult;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class OmokStatTest {

    private static final LocalDateTime ENDED_AT = LocalDateTime.of(2026, 12, 22, 12, 0);

    @Test
    void 처음_점수는_1000점이다() {
        assertThat(new OmokStat().getScore()).isEqualTo(1000);
    }

    @Test
    void 이기면_20점_오르고_연승이_이어진다() {
        OmokStat stat = new OmokStat();

        stat.add(GameResult.WIN, ENDED_AT);
        stat.add(GameResult.WIN, ENDED_AT);

        assertThat(stat.getScore()).isEqualTo(1040);
        assertThat(stat.getWinStreak()).isEqualTo(2);
        assertThat(stat.getBestWinStreak()).isEqualTo(2);
    }

    @Test
    void 지면_15점_내려가고_지금_연승만_0이_된다() {
        OmokStat stat = new OmokStat();
        stat.add(GameResult.WIN, ENDED_AT);
        stat.add(GameResult.WIN, ENDED_AT);

        stat.add(GameResult.LOSS, ENDED_AT);

        assertThat(stat.getScore()).isEqualTo(1025);
        assertThat(stat.getWinStreak()).isZero();
        assertThat(stat.getBestWinStreak()).isEqualTo(2);
    }

    @Test
    void 무승부는_점수도_연승도_그대로다() {
        OmokStat stat = new OmokStat();
        stat.add(GameResult.WIN, ENDED_AT);

        stat.add(GameResult.DRAW, ENDED_AT);
        stat.add(GameResult.WIN, ENDED_AT);

        assertThat(stat.getScore()).isEqualTo(1040);
        assertThat(stat.getWinStreak()).isEqualTo(2);
    }

    @Test
    void 최고_연승은_더_긴_연승이_나와야_바뀐다() {
        OmokStat stat = new OmokStat();
        stat.add(GameResult.WIN, ENDED_AT);
        stat.add(GameResult.WIN, ENDED_AT);
        stat.add(GameResult.WIN, ENDED_AT);
        stat.add(GameResult.LOSS, ENDED_AT);

        stat.add(GameResult.WIN, ENDED_AT);

        assertThat(stat.getWinStreak()).isEqualTo(1);
        assertThat(stat.getBestWinStreak()).isEqualTo(3);
    }

    @Test
    void 점수는_0_밑으로_내려가지_않는다() {
        OmokStat stat = new OmokStat();

        // 1000점에서 66번 지면 10점, 한 번 더 지면 0점에서 멈춘다
        for (int i = 0; i < 67; i++) {
            stat.add(GameResult.LOSS, ENDED_AT);
        }
        assertThat(stat.getScore()).isZero();

        stat.add(GameResult.LOSS, ENDED_AT);
        assertThat(stat.getScore()).isZero();
    }
}
