package grep.teum.domain.game.record.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.dto.response.OmokGameResponse;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.record.dto.response.FriendOmokRecordResponse;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse.Ranker;
import grep.teum.domain.game.record.enums.GameResult;
import grep.teum.domain.game.record.enums.OmokTier;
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
        return new OmokBoardResult(black, white, false, game);
    }

    // loser가 진 판을 저장한다
    private void saveGame(Long black, Long white, Long loser) {
        GameStatus status = loser.equals(black) ? GameStatus.WHITE_WIN : GameStatus.BLACK_WIN;
        gameRecordService.save(result(black, white, status));
    }

    @Test
    void 둔_판이_없으면_1000점_JUNIOR에서_시작하고_나머지는_0이다() {
        assertThat(gameRecordService.getPlayer(me))
                .isEqualTo(new GamePlayerResponse("전적나", 1000, OmokTier.JUNIOR, 0, 0, 0, 0, 0));
    }

    @Test
    void 흑으로든_백으로든_이긴_판은_승_진_판은_패로_센다() {
        saveGame(me, rival, rival); // 흑으로 승
        saveGame(rival, me, rival); // 백으로 승
        saveGame(me, rival, me); // 흑으로 패

        // 나: 1000 + 20 + 20 - 15, 2연승 뒤 져서 지금 연승 0. 상대: 1000 - 15 - 15 + 20 = 990이라 INTERN으로 내려간다
        assertThat(gameRecordService.getPlayer(me))
                .isEqualTo(new GamePlayerResponse("전적나", 1025, OmokTier.JUNIOR, 2, 1, 0, 0, 2));
        assertThat(gameRecordService.getPlayer(rival))
                .isEqualTo(new GamePlayerResponse("전적상대", 990, OmokTier.INTERN, 1, 2, 0, 1, 1));
    }

    @Test
    void 최근_5판을_최근_것부터_내_입장의_결과와_상대_닉네임으로_준다() {
        for (int i = 0; i < 5; i++) {
            saveGame(me, rival, rival);
        }
        saveGame(rival, me, me); // 가장 최근: 백으로 패

        MyGameRecordResponse record = gameRecordService.getMyRecord(me);

        assertThat(record.me()).isEqualTo(new GamePlayerResponse("전적나", 1085, OmokTier.JUNIOR, 5, 1, 0, 0, 5));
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

        assertThat(gameRecordService.getPlayer(me))
                .isEqualTo(new GamePlayerResponse("전적나", 1000, OmokTier.JUNIOR, 0, 0, 1, 0, 0));
        assertThat(gameRecordService.getPlayer(rival))
                .isEqualTo(new GamePlayerResponse("전적상대", 1000, OmokTier.JUNIOR, 0, 0, 1, 0, 0));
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

    private Long newMember(String nickname, String friendCode) {
        return memberRepository
                .save(Member.createByEmail(friendCode + "@test.com", "pw", nickname, friendCode))
                .getId();
    }

    @Test
    void 랭킹은_점수_승_수_승률_먼저_오른_순이다() {
        Long sandbag = newMember("샌드백", "RANK000000");
        Long first = newMember("랭킹A", "RANK000001"); // 3승 0패: 1060점
        Long third = newMember("랭킹B", "RANK000002"); // 3승 2패: 1030점. 승 수가 많아도 점수가 낮으면 아래다
        Long second = newMember("랭킹C", "RANK000003"); // 2승 0패: 1040점
        Long fourth = newMember("랭킹D", "RANK000004"); // 1승 0패, 먼저 오름
        Long fifth = newMember("랭킹E", "RANK000005"); // 1승 0패, 나중에 오름
        for (int i = 0; i < 3; i++) {
            saveGame(third, sandbag, sandbag);
        }
        saveGame(third, sandbag, third);
        saveGame(third, sandbag, third);
        for (int i = 0; i < 3; i++) {
            saveGame(first, sandbag, sandbag);
        }
        saveGame(second, sandbag, sandbag);
        saveGame(second, sandbag, sandbag);
        saveGame(fourth, sandbag, sandbag);
        saveGame(sandbag, fifth, sandbag);

        List<Ranker> rankers = gameRecordService.getRanking("랭킹", 0).rankers();

        assertThat(rankers).extracting(Ranker::nickname).containsExactly("랭킹A", "랭킹C", "랭킹B", "랭킹D", "랭킹E");
        assertThat(rankers).extracting(Ranker::rank).isSorted().doesNotHaveDuplicates();
        assertThat(rankers.get(0))
                .isEqualTo(new Ranker(rankers.get(0).rank(), "랭킹A", 1060, OmokTier.JUNIOR, 3, 0, 0, 100.0, 3));
        assertThat(rankers.get(2))
                .isEqualTo(new Ranker(rankers.get(2).rank(), "랭킹B", 1030, OmokTier.JUNIOR, 3, 2, 0, 60.0, 0));
    }

    @Test
    void 닉네임으로_찾으면_전체_랭킹의_순위를_그대로_준다() {
        Long sandbag = newMember("샌드백", "RANK000010");
        Long winner = newMember("검색승자", "RANK000011");
        Long loser = newMember("검색패자", "RANK000012");
        saveGame(winner, loser, loser);
        saveGame(loser, sandbag, sandbag);

        List<Ranker> all = gameRecordService.getRanking("검색", 0).rankers();
        List<Ranker> found = gameRecordService.getRanking("패자", 0).rankers();

        assertThat(found).hasSize(1);
        assertThat(found.getFirst()).isEqualTo(all.get(1));
        assertThat(found.getFirst().nickname()).isEqualTo("검색패자");
    }

    @Test
    void 검색어에_맞는_회원이_없으면_빈_목록이다() {
        OmokRankingResponse ranking = gameRecordService.getRanking("없는닉네임검색어", 0);

        assertThat(ranking.rankers()).isEmpty();
        assertThat(ranking.hasNext()).isFalse();
    }

    @Test
    void 검색어의_퍼센트는_글자_그대로_찾는다() {
        saveGame(me, rival, rival);

        assertThat(gameRecordService.getRanking("%", 0).rankers())
                .extracting(Ranker::nickname)
                .doesNotContain("전적나", "전적상대");
    }

    @Test
    void 한_쪽에_20명씩_나누고_다음_쪽이_있는지_알려_준다() {
        for (int i = 0; i < 11; i++) {
            Long black = newMember("쪽넘김" + (i * 2), "PAGE%06d".formatted(i * 2));
            Long white = newMember("쪽넘김" + (i * 2 + 1), "PAGE%06d".formatted(i * 2 + 1));
            gameRecordService.save(result(black, white, GameStatus.DRAW));
        }

        OmokRankingResponse firstPage = gameRecordService.getRanking("쪽넘김", 0);
        OmokRankingResponse secondPage = gameRecordService.getRanking("쪽넘김", 1);

        assertThat(firstPage.rankers()).hasSize(20);
        assertThat(firstPage.hasNext()).isTrue();
        assertThat(secondPage.rankers()).hasSize(2);
        assertThat(secondPage.hasNext()).isFalse();
    }

    @Test
    void 탈퇴한_회원은_랭킹에서_빠지고_뒤_사람의_순위가_당겨진다() {
        Long sandbag = newMember("샌드백", "RANK000020");
        Long first = newMember("탈퇴순위1", "RANK000021"); // 2승
        Long withdrawn = newMember("탈퇴순위2", "RANK000022"); // 1승 0패
        Long third = newMember("탈퇴순위3", "RANK000023"); // 1승 1패
        saveGame(first, sandbag, sandbag);
        saveGame(first, sandbag, sandbag);
        saveGame(withdrawn, sandbag, sandbag);
        saveGame(third, sandbag, sandbag);
        saveGame(third, sandbag, third);
        List<Ranker> before = gameRecordService.getRanking("탈퇴순위", 0).rankers();

        memberRepository.findById(withdrawn).orElseThrow().withdraw(LocalDateTime.now());

        List<Ranker> after = gameRecordService.getRanking("탈퇴순위", 0).rankers();
        assertThat(after).extracting(Ranker::nickname).containsExactly("탈퇴순위1", "탈퇴순위3");
        assertThat(after.get(0).rank()).isEqualTo(before.get(0).rank());
        assertThat(after.get(1).rank()).isEqualTo(before.get(2).rank() - 1);
    }

    // ===== 친구 대국 (#373) =====

    private void saveFriendGame(Long black, Long white, GameStatus status) {
        gameRecordService.save(new OmokBoardResult(
                black, white, true, result(black, white, status).game()));
    }

    @Test
    void 친구_대국은_점수와_최근_기록에_남지_않고_상대_전적에만_남는다() {
        saveFriendGame(me, rival, GameStatus.BLACK_WIN); // 흑으로 승
        saveFriendGame(rival, me, GameStatus.WHITE_WIN); // 백으로 승
        saveFriendGame(rival, me, GameStatus.BLACK_WIN); // 백으로 패
        saveFriendGame(me, rival, GameStatus.DRAW);
        saveGame(me, rival, rival); // 랜덤 매칭은 상대 전적에 넣지 않는다

        assertThat(gameRecordService.getFriendRecords(me))
                .containsExactly(new FriendOmokRecordResponse(rival, 2, 1, 1));
        assertThat(gameRecordService.getFriendRecords(rival))
                .containsExactly(new FriendOmokRecordResponse(me, 1, 2, 1));
        assertThat(gameRecordService.getPlayer(me))
                .isEqualTo(new GamePlayerResponse("전적나", 1020, OmokTier.JUNIOR, 1, 0, 0, 1, 1));
        assertThat(gameRecordService.getMyRecord(me).recentGames()).hasSize(1);
    }

    @Test
    void 친구_대국을_둔_적이_없으면_상대_전적은_비어_있다() {
        saveGame(me, rival, rival);

        assertThat(gameRecordService.getFriendRecords(me)).isEmpty();
    }
}
