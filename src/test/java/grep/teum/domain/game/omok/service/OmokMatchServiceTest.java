package grep.teum.domain.game.omok.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import grep.teum.domain.game.omok.dto.OmokMatchResult;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.enums.OmokTier;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class OmokMatchServiceTest {

    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final OmokMatchRepository omokMatchRepository = new OmokMatchRepository();
    private final GameRecordService gameRecordService = mock(GameRecordService.class);
    private final OmokMatchService omokMatchService =
            new OmokMatchService(omokGameRepository, omokMatchRepository, gameRecordService);

    // ===== 예외: 이미 대기 중, 이미 대국 중 =====

    @Test
    void 이미_대기_중인_회원이_또_누르면_예외() {
        omokMatchService.match(7L);

        assertThatThrownBy(() -> omokMatchService.match(7L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_ALREADY_WAITING_EXCEPTION);
    }

    @Test
    void 이미_대국_중인_회원이_또_누르면_예외() {
        omokMatchService.match(7L);
        omokMatchService.match(12L);

        assertThatThrownBy(() -> omokMatchService.match(7L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_ALREADY_PLAYING_EXCEPTION);
    }

    @Test
    void 대국_중인_회원이_누른_것은_대기_목록에_들어가지_않는다() {
        omokMatchService.match(7L);
        omokMatchService.match(12L);
        assertThatThrownBy(() -> omokMatchService.match(7L)).isInstanceOf(BusinessException.class);

        // 7번이 줄에 들어갔다면 20번과 판이 만들어졌을 것이다
        assertThat(omokMatchService.match(20L)).isEmpty();
    }

    // ===== 정상: 1명이면 기다리고, 2명이면 판 =====

    @Test
    void 혼자면_판이_만들어지지_않고_기다린다() {
        assertThat(omokMatchService.match(7L)).isEmpty();
        assertThat(omokMatchRepository.isWaiting(7L)).isTrue();
    }

    @Test
    void 두_명이_모이면_먼저_기다린_사람이_흑인_판이_만들어진다() {
        omokMatchService.match(7L);

        GamePlayerResponse seven = new GamePlayerResponse("일곱", 1045, OmokTier.JUNIOR, 3, 1, 0, 2, 3);
        GamePlayerResponse twelve = new GamePlayerResponse("열둘", 1000, OmokTier.JUNIOR, 0, 0, 1, 0, 0);
        when(gameRecordService.getPlayer(7L)).thenReturn(seven);
        when(gameRecordService.getPlayer(12L)).thenReturn(twelve);

        Optional<OmokMatchResult> match = omokMatchService.match(12L);

        assertThat(match).isPresent();
        assertThat(match.get().game().getBlackMemberId()).isEqualTo(7L);
        assertThat(match.get().game().getWhiteMemberId()).isEqualTo(12L);
        assertThat(match.get().black()).isEqualTo(seven);
        assertThat(match.get().white()).isEqualTo(twelve);
    }

    // ===== 전적을 찾지 못하면 판을 만들지 않는다. 아무도 모르는 판이 시간 초과로 끝나 전적에 남지 않게 (#271) =====

    @Test
    void 흑의_전적을_찾지_못하면_판을_만들지_않고_흑은_계속_기다린다() {
        omokMatchService.match(7L);
        when(gameRecordService.getPlayer(7L)).thenThrow(new IllegalStateException("DB 연결 끊김"));

        assertThatThrownBy(() -> omokMatchService.match(12L)).hasMessage("DB 연결 끊김");

        assertNoGameAndSevenStillWaits();
    }

    @Test
    void 백의_전적을_찾지_못하면_판을_만들지_않고_흑은_계속_기다린다() {
        omokMatchService.match(7L);
        when(gameRecordService.getPlayer(12L)).thenThrow(new IllegalStateException("DB 연결 끊김"));

        assertThatThrownBy(() -> omokMatchService.match(12L)).hasMessage("DB 연결 끊김");

        assertNoGameAndSevenStillWaits();
        // 다음에 누른 사람과 바로 판이 생기고 7번이 그대로 흑이다
        assertThat(omokMatchService.match(20L).orElseThrow().game().getBlackMemberId())
                .isEqualTo(7L);
    }

    private void assertNoGameAndSevenStillWaits() {
        assertThat(omokGameRepository.findAll()).isEmpty();
        assertThat(omokGameRepository.findGameIdByMemberId(7L)).isEmpty();
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).isEmpty();
        assertThat(omokMatchRepository.isWaiting(7L)).isTrue();
        assertThat(omokMatchRepository.isWaiting(12L)).isFalse();
    }

    @Test
    void 판이_만들어지면_대기_목록이_비고_두_회원_모두_그_판에_적힌다() {
        omokMatchService.match(7L);
        String gameId = omokMatchService.match(12L).orElseThrow().game().getId();

        assertThat(omokMatchRepository.getWaitingSize()).isZero();
        assertThat(omokGameRepository.findById(gameId)).isPresent();
        assertThat(omokGameRepository.findGameIdByMemberId(7L)).contains(gameId);
        assertThat(omokGameRepository.findGameIdByMemberId(12L)).contains(gameId);
    }

    @Test
    void 판_번호는_자르지_않은_UUID다() {
        // 끝난 판의 번호는 전적에 unique로 영구히 남는다. 잘라 쓰면 판이 쌓일수록 번호가 겹쳐 전적이 빠진다
        omokMatchService.match(7L);
        String gameId = omokMatchService.match(12L).orElseThrow().game().getId();

        assertThat(UUID.fromString(gameId)).hasToString(gameId);
    }

    // ===== 취소: 대기 중에 나가면 줄에서 빠진다 =====

    @Test
    void 대기_목록에_없는_회원을_취소해도_에러가_나지_않는다() {
        assertThatCode(() -> omokMatchService.cancel(7L)).doesNotThrowAnyException();
    }

    @Test
    void 취소한_회원은_다음_사람과_매칭되지_않는다() {
        omokMatchService.match(7L);

        omokMatchService.cancel(7L);

        assertThat(omokMatchService.match(12L)).isEmpty();
        assertThat(omokMatchRepository.isWaiting(7L)).isFalse();
    }

    // ===== 동시성: 여러 명이 한꺼번에 눌러도 한 사람은 판 하나에만 =====

    @Test
    void 백_명이_동시에_누르면_판이_정확히_오십_개_만들어진다() throws InterruptedException {
        int people = 100;
        ExecutorService executor = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(people);
        ConcurrentLinkedQueue<OmokGame> games = new ConcurrentLinkedQueue<>();

        for (long memberId = 1; memberId <= people; memberId++) {
            long id = memberId;
            executor.submit(() -> {
                try {
                    start.await();
                    omokMatchService.match(id).map(OmokMatchResult::game).ifPresent(games::add);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        // 판 50개, 그 안의 흑·백 100명이 모두 다른 사람
        assertThat(games).hasSize(50);
        List<Long> players = games.stream()
                .flatMap(game -> Stream.of(game.getBlackMemberId(), game.getWhiteMemberId()))
                .toList();
        assertThat(players).doesNotHaveDuplicates().hasSize(people);
        assertThat(omokMatchRepository.getWaitingSize()).isZero();
    }

    @Test
    void AI_대전은_기다리지_않고_바로_회원이_흑인_판이_생긴다() {
        OmokMatchResult match = omokMatchService.matchWithAi(7L);

        assertThat(match.game().getBlackMemberId()).isEqualTo(7L);
        assertThat(match.game().isAgainstAi()).isTrue();
        assertThat(match.white()).isEqualTo(OmokAi.PLAYER);
        assertThat(omokGameRepository.findGameIdByMemberId(7L))
                .contains(match.game().getId());
    }

    @Test
    void AI_대전은_다른_사람의_매칭_대기를_건드리지_않는다() {
        omokMatchService.match(7L);

        omokMatchService.matchWithAi(12L);

        assertThat(omokMatchRepository.isWaiting(7L)).isTrue();
        assertThat(omokGameRepository.findGameIdByMemberId(7L)).isEmpty();
    }

    @Test
    void 대기_중이거나_대국_중이면_AI_대전을_시작할_수_없다() {
        omokMatchService.match(7L);
        assertThatThrownBy(() -> omokMatchService.matchWithAi(7L))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_ALREADY_WAITING_EXCEPTION);

        omokMatchService.matchWithAi(12L);
        assertThatThrownBy(() -> omokMatchService.matchWithAi(12L))
                .extracting("errorCode")
                .isEqualTo(ErrorCode.OMOK_ALREADY_PLAYING_EXCEPTION);
    }
}
