package grep.teum.domain.game.arcade.entity;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.game.arcade.enums.ArcadeGame;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ArcadeRecordTest {

    private static final LocalDateTime FIRST_AT = LocalDateTime.of(2026, 12, 22, 12, 0);
    private static final LocalDateTime SECOND_AT = FIRST_AT.plusMinutes(1);

    private final ArcadeRecord record = new ArcadeRecord(1L, ArcadeGame.HTTP_STATUS);

    @Test
    void 처음_끝낸_판이_최고_기록이_된다() {
        boolean newBest = record.addPlay(3, 50_000, FIRST_AT);

        assertThat(newBest).isTrue();
        assertThat(record.getPlayCount()).isEqualTo(1);
        assertThat(record.getBestScore()).isEqualTo(3);
        assertThat(record.getBestElapsedMs()).isEqualTo(50_000);
        assertThat(record.getBestPlayedAt()).isEqualTo(FIRST_AT);
    }

    @Test
    void 점수가_높으면_더_느려도_최고_기록이_된다() {
        record.addPlay(7, 20_000, FIRST_AT);

        boolean newBest = record.addPlay(8, 90_000, SECOND_AT);

        assertThat(newBest).isTrue();
        assertThat(record.getBestScore()).isEqualTo(8);
        assertThat(record.getBestElapsedMs()).isEqualTo(90_000);
        assertThat(record.getBestPlayedAt()).isEqualTo(SECOND_AT);
    }

    @Test
    void 점수가_같으면_더_빨라야_최고_기록이_된다() {
        record.addPlay(7, 30_000, FIRST_AT);

        assertThat(record.addPlay(7, 30_000, SECOND_AT)).isFalse();
        assertThat(record.addPlay(7, 29_999, SECOND_AT)).isTrue();
        assertThat(record.getBestElapsedMs()).isEqualTo(29_999);
    }

    @Test
    void 점수가_낮으면_더_빨라도_판_수만_오른다() {
        record.addPlay(7, 30_000, FIRST_AT);

        boolean newBest = record.addPlay(6, 1_000, SECOND_AT);

        assertThat(newBest).isFalse();
        assertThat(record.getPlayCount()).isEqualTo(2);
        assertThat(record.getBestScore()).isEqualTo(7);
        assertThat(record.getBestElapsedMs()).isEqualTo(30_000);
        assertThat(record.getBestPlayedAt()).isEqualTo(FIRST_AT);
    }
}
