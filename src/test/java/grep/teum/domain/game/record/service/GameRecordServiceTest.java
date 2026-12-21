package grep.teum.domain.game.record.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.dto.response.OmokGameResponse;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.enums.GameResult;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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

    // 결과만 정한 판. 전적은 판 번호, 두 회원, 결과, 수 개수만 본다
    private static OmokBoardResult result(Long black, Long white, GameStatus status) {
        OmokGameResponse game = new OmokGameResponse(
                UUID.randomUUID().toString(),
                15,
                null,
                null,
                status,
                null,
                List.of(),
                List.of(),
                false,
                null,
                false,
                0,
                null,
                false,
                Map.of(),
                false);
        return new OmokBoardResult(black, white, game);
    }

    // loser가 진 판을 저장한다
    private void saveGame(Long black, Long white, Long loser) {
        GameStatus status = loser.equals(black) ? GameStatus.WHITE_WIN : GameStatus.BLACK_WIN;
        gameRecordService.save(result(black, white, status));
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

    @Test
    void 두는_중인_판은_남기지_않는다() {
        assertThatThrownBy(() -> gameRecordService.save(result(me, rival, GameStatus.PLAYING)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(gameRecordService.getMyRecord(me).recentGames()).isEmpty();
    }

    @Test
    void 무승부는_두_사람_모두_무로_세고_최근_대국에도_무로_준다() {
        gameRecordService.save(result(me, rival, GameStatus.DRAW));

        assertThat(gameRecordService.getPlayer(me)).isEqualTo(new GamePlayerResponse("전적나", 0, 0, 1));
        assertThat(gameRecordService.getPlayer(rival)).isEqualTo(new GamePlayerResponse("전적상대", 0, 0, 1));
        assertThat(gameRecordService.getMyRecord(rival).recentGames().getFirst().result())
                .isEqualTo(GameResult.DRAW);
    }

    @Test
    void 백으로_이긴_판은_최근_대국에_승으로_준다() {
        saveGame(rival, me, rival); // 백으로 승

        assertThat(gameRecordService.getMyRecord(me).recentGames().getFirst().result())
                .isEqualTo(GameResult.WIN);
        assertThat(gameRecordService.getMyRecord(rival).recentGames().getFirst().result())
                .isEqualTo(GameResult.LOSS);
    }
}
