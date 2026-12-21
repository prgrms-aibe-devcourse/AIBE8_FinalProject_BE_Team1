package grep.teum.domain.game.record.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.enums.GameResult;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class GameRecordServiceTest {

    @Autowired
    private GameRecordService gameRecordService;

    @Autowired
    private MemberRepository memberRepository;

    private Long me;
    private Long rival;

    @BeforeEach
    void setUp() {
        me = memberRepository
                .save(Member.createByEmail("record-me@test.com", "pw", "전적나", "RECORD0001"))
                .getId();
        rival = memberRepository
                .save(Member.createByEmail("record-rival@test.com", "pw", "전적상대", "RECORD0002"))
                .getId();
    }

    // 흑이 기권해서 백이 이긴 판 / 백이 기권해서 흑이 이긴 판을 저장한다
    private void saveGame(Long black, Long white, Long loser) {
        OmokGame game = new OmokGame(UUID.randomUUID().toString(), black, white, Instant.now());
        game.resignBy(loser);
        gameRecordService.save(game);
    }

    @Test
    void 둔_판이_없으면_모두_0이다() {
        assertThat(gameRecordService.getPlayer(me)).isEqualTo(new GamePlayerResponse("전적나", 0, 0, 0));
    }

    @Test
    void 흑으로든_백으로든_이긴_판은_승_진_판은_패로_센다() {
        saveGame(me, rival, rival); // 흑으로 승
        saveGame(rival, me, rival); // 백으로 승
        saveGame(me, rival, me); // 흑으로 패

        assertThat(gameRecordService.getPlayer(me)).isEqualTo(new GamePlayerResponse("전적나", 2, 1, 0));
        assertThat(gameRecordService.getPlayer(rival)).isEqualTo(new GamePlayerResponse("전적상대", 1, 2, 0));
    }

    @Test
    void 최근_5판을_최근_것부터_내_입장의_결과와_상대_닉네임으로_준다() {
        for (int i = 0; i < 5; i++) {
            saveGame(me, rival, rival);
        }
        saveGame(rival, me, me); // 가장 최근: 백으로 패

        MyGameRecordResponse record = gameRecordService.getMyRecord(me);

        assertThat(record.me()).isEqualTo(new GamePlayerResponse("전적나", 5, 1, 0));
        assertThat(record.recentGames()).hasSize(5);
        RecentGame latest = record.recentGames().getFirst();
        assertThat(latest.result()).isEqualTo(GameResult.LOSS);
        assertThat(latest.opponentNickname()).isEqualTo("전적상대");
        assertThat(record.recentGames().get(1).result()).isEqualTo(GameResult.WIN);
    }

    @Test
    void 탈퇴한_상대는_닉네임이_null이다() {
        saveGame(me, rival, rival);
        memberRepository.findById(rival).orElseThrow().withdraw(LocalDateTime.now());

        MyGameRecordResponse record = gameRecordService.getMyRecord(me);

        assertThat(record.recentGames().getFirst().opponentNickname()).isNull();
        assertThat(gameRecordService.getPlayer(rival).nickname()).isNull();
    }
}
