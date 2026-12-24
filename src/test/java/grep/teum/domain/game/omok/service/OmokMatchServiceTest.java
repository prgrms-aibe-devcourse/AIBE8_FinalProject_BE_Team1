package grep.teum.domain.game.omok.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.game.omok.dto.OmokInvite;
import grep.teum.domain.game.omok.dto.OmokInviteResult;
import grep.teum.domain.game.omok.dto.OmokMatchResult;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.omok.repository.OmokInviteRepository;
import grep.teum.domain.game.omok.repository.OmokMatchRepository;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.enums.OmokTier;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;

class OmokMatchServiceTest {

    private final OmokGameRepository omokGameRepository = new OmokGameRepository();
    private final OmokMatchRepository omokMatchRepository = new OmokMatchRepository();
    private final GameRecordService gameRecordService = mock(GameRecordService.class);
    private final OmokSessionRepository omokSessionRepository = new OmokSessionRepository();
    private final FriendService friendService = mock(FriendService.class);
    private final MemberService memberService = mock(MemberService.class);
    private final OmokMatchService omokMatchService = new OmokMatchService(
            omokGameRepository,
            omokMatchRepository,
            new OmokInviteRepository(),
            omokSessionRepository,
            gameRecordService,
            friendService,
            memberService);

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

    // ===== 친구 대국 초대 (#373) =====

    private void online(Long memberId) {
        omokSessionRepository.save(memberId, mock(WebSocketSession.class));
    }

    private void makeFriends(Long memberId, Long friendId) {
        when(friendService.existsFriendBetween(memberId, friendId)).thenReturn(true);
        when(friendService.existsFriendBetween(friendId, memberId)).thenReturn(true);
        for (Long id : List.of(memberId, friendId)) {
            Member member = mock(Member.class);
            when(member.getNickname()).thenReturn("회원" + id);
            when(memberService.getMember(id)).thenReturn(member);
            online(id);
        }
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call).extracting("errorCode").isEqualTo(errorCode);
    }

    @Test
    void 친구가_수락하면_친구_대국이_만들어지고_초대는_사라진다() {
        makeFriends(7L, 12L);
        OmokInvite invite = omokMatchService.invite(7L, 12L).invite();
        assertThat(invite.inviterNickname()).isEqualTo("회원7");
        assertThat(invite.inviteeNickname()).isEqualTo("회원12");

        OmokMatchResult match = omokMatchService.acceptInvite(12L, 7L);

        assertThat(match.game().isFriendGame()).isTrue();
        assertThat(List.of(match.game().getBlackMemberId(), match.game().getWhiteMemberId()))
                .containsExactlyInAnyOrder(7L, 12L);
        assertThat(omokGameRepository.findGameIdByMemberId(7L))
                .contains(match.game().getId());
        assertThat(omokGameRepository.findGameIdByMemberId(12L))
                .contains(match.game().getId());
        assertThat(omokMatchService.findInvites(7L)).isEmpty();
        assertThat(match.closedInvites()).isEmpty();
        assertError(() -> omokMatchService.acceptInvite(12L, 7L), ErrorCode.OMOK_INVITE_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 친구_대국의_흑은_초대한_사람일_때도_받은_사람일_때도_있다() {
        makeFriends(7L, 12L);
        Set<Long> blacks = new HashSet<>();
        // 100판 모두 같은 사람이 흑일 확률은 사실상 0이다
        for (int i = 0; i < 100; i++) {
            omokMatchService.invite(7L, 12L);
            blacks.add(omokMatchService.acceptInvite(12L, 7L).game().getBlackMemberId());
            omokGameRepository.deleteMember(7L);
            omokGameRepository.deleteMember(12L);
        }
        assertThat(blacks).containsExactlyInAnyOrder(7L, 12L);
    }

    @Test
    void 친구가_아니거나_번호가_없으면_초대할_수_없다() {
        online(12L);
        assertError(() -> omokMatchService.invite(7L, 12L), ErrorCode.NOT_FRIEND_EXCEPTION);
        assertError(() -> omokMatchService.invite(7L, null), ErrorCode.NOT_FRIEND_EXCEPTION);
    }

    @Test
    void 친구가_대국_중이거나_접속해_있지_않으면_초대할_수_없다() {
        makeFriends(7L, 12L);
        omokMatchService.matchWithAi(12L);
        assertError(() -> omokMatchService.invite(7L, 12L), ErrorCode.OMOK_FRIEND_PLAYING_EXCEPTION);

        makeFriends(7L, 20L);
        omokSessionRepository.deleteByMemberId(
                20L, omokSessionRepository.findByMemberId(20L).orElseThrow());
        assertError(() -> omokMatchService.invite(7L, 20L), ErrorCode.OMOK_FRIEND_OFFLINE_EXCEPTION);
        assertThat(omokMatchService.findInvites(7L)).isEmpty();
    }

    @Test
    void 초대를_보낸_동안에는_다른_초대도_대전_찾기도_할_수_없다() {
        makeFriends(7L, 12L);
        makeFriends(7L, 20L);
        omokMatchService.invite(7L, 12L);

        assertError(() -> omokMatchService.invite(7L, 20L), ErrorCode.OMOK_ALREADY_INVITED_EXCEPTION);
        assertError(() -> omokMatchService.match(7L), ErrorCode.OMOK_ALREADY_INVITED_EXCEPTION);
        assertError(() -> omokMatchService.matchWithAi(7L), ErrorCode.OMOK_ALREADY_INVITED_EXCEPTION);
    }

    @Test
    void 대기_중이거나_대국_중이면_초대할_수_없다() {
        makeFriends(7L, 12L);
        omokMatchService.match(7L);
        assertError(() -> omokMatchService.invite(7L, 12L), ErrorCode.OMOK_ALREADY_WAITING_EXCEPTION);

        omokMatchService.matchWithAi(12L);
        assertError(() -> omokMatchService.invite(12L, 7L), ErrorCode.OMOK_ALREADY_PLAYING_EXCEPTION);
    }

    @Test
    void 서로_초대하면_바로_판이_만들어진다() {
        makeFriends(7L, 12L);
        omokMatchService.invite(7L, 12L);

        OmokInviteResult result = omokMatchService.invite(12L, 7L);

        assertThat(result.invite()).isNull();
        assertThat(result.match().game().isFriendGame()).isTrue();
        assertThat(omokMatchService.findInvites(7L)).isEmpty();
    }

    @Test
    void 대전_찾기_중인_친구가_수락하면_대기_줄에서_빠진다() {
        makeFriends(7L, 12L);
        omokMatchService.match(12L);
        omokMatchService.invite(7L, 12L);

        omokMatchService.acceptInvite(12L, 7L);

        assertThat(omokMatchRepository.isWaiting(12L)).isFalse();
        assertThat(omokMatchService.match(30L)).isEmpty();
    }

    @Test
    void 대국을_시작하면_그_사람이_받은_다른_초대와_보낸_초대가_사라진다() {
        makeFriends(7L, 12L);
        makeFriends(20L, 12L);
        makeFriends(12L, 30L);
        omokMatchService.invite(7L, 12L);
        omokMatchService.invite(20L, 12L);
        omokMatchService.invite(12L, 30L);

        OmokMatchResult match = omokMatchService.acceptInvite(12L, 7L);

        assertThat(match.closedInvites()).extracting(OmokInvite::inviterId).containsExactlyInAnyOrder(20L, 12L);
        assertError(() -> omokMatchService.acceptInvite(12L, 20L), ErrorCode.OMOK_INVITE_NOT_FOUND_EXCEPTION);
        assertError(() -> omokMatchService.acceptInvite(30L, 12L), ErrorCode.OMOK_INVITE_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 초대는_30초가_되면_사라지고_그_전에는_남는다() {
        makeFriends(7L, 12L);
        OmokInvite invite = omokMatchService.invite(7L, 12L).invite();

        assertThat(omokMatchService.expireInvites(invite.expiresAt().minusMillis(1)))
                .isEmpty();
        assertThat(omokMatchService.expireInvites(invite.expiresAt())).containsExactly(invite);
        assertError(() -> omokMatchService.acceptInvite(12L, 7L), ErrorCode.OMOK_INVITE_NOT_FOUND_EXCEPTION);
        assertThat(omokMatchService.invite(7L, 12L).invite()).isNotNull();
    }

    @Test
    void 거절과_취소는_초대를_지우고_남의_초대는_건드리지_않는다() {
        makeFriends(7L, 12L);
        omokMatchService.invite(7L, 12L);

        assertThat(omokMatchService.rejectInvite(20L, 7L)).isEmpty();
        assertError(() -> omokMatchService.acceptInvite(20L, 7L), ErrorCode.OMOK_INVITE_NOT_FOUND_EXCEPTION);
        assertThat(omokMatchService.cancelInvite(12L)).isEmpty();
        assertThat(omokMatchService.rejectInvite(12L, 7L)).hasSize(1);
        assertThat(omokMatchService.rejectInvite(12L, 7L)).isEmpty();

        omokMatchService.invite(7L, 12L);
        assertThat(omokMatchService.cancelInvite(7L)).hasSize(1);
    }

    @Test
    void 초대한_뒤_친구를_끊으면_수락할_수_없다() {
        makeFriends(7L, 12L);
        omokMatchService.invite(7L, 12L);
        when(friendService.existsFriendBetween(12L, 7L)).thenReturn(false);

        assertError(() -> omokMatchService.acceptInvite(12L, 7L), ErrorCode.NOT_FRIEND_EXCEPTION);
        assertThat(omokGameRepository.findAll()).isEmpty();
    }

    @Test
    void 연결이_끊기면_보낸_초대와_받은_초대가_모두_사라진다() {
        makeFriends(7L, 12L);
        makeFriends(12L, 20L);
        omokMatchService.invite(7L, 12L);
        omokMatchService.invite(12L, 20L);

        assertThat(omokMatchService.leave(12L)).hasSize(2);
        assertThat(omokMatchService.findInvites(7L)).isEmpty();
    }

    @Test
    void 수락과_취소와_대전_찾기가_동시에_와도_한_사람은_한_판만_둔다() throws Exception {
        makeFriends(7L, 12L);
        makeFriends(20L, 12L);
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (int round = 0; round < 200; round++) {
                omokMatchService.invite(7L, 12L);
                omokMatchService.invite(20L, 12L);
                CountDownLatch start = new CountDownLatch(1);
                List<Callable<Object>> calls = List.of(
                        () -> omokMatchService.acceptInvite(12L, 7L),
                        () -> omokMatchService.acceptInvite(12L, 7L),
                        () -> omokMatchService.acceptInvite(12L, 20L),
                        () -> omokMatchService.cancelInvite(7L),
                        () -> omokMatchService.match(12L),
                        () -> omokMatchService.match(7L),
                        () -> omokMatchService.matchWithAi(12L));
                List<Future<Object>> futures = calls.stream()
                        .map(call -> pool.submit(() -> {
                            start.await();
                            return call.call();
                        }))
                        .toList();
                start.countDown();
                for (Future<Object> future : futures) {
                    try {
                        future.get();
                    } catch (ExecutionException e) {
                        assertThat(e.getCause()).isInstanceOf(BusinessException.class);
                    }
                }

                List<Long> players = omokGameRepository.findAll().stream()
                        .filter(game -> game.getStatus() == GameStatus.PLAYING)
                        .flatMap(game -> Stream.of(game.getBlackMemberId(), game.getWhiteMemberId()))
                        .filter(id -> !id.equals(OmokGame.AI_MEMBER_ID))
                        .toList();
                assertThat(players).doesNotHaveDuplicates();
                for (Long id : List.of(7L, 12L, 20L)) {
                    // 대국 중인 사람에게 남은 초대나 대기가 없다
                    if (players.contains(id)) {
                        assertThat(omokMatchService.findInvites(id)).isEmpty();
                        assertThat(omokMatchRepository.isWaiting(id)).isFalse();
                    }
                    omokMatchService.leave(id);
                    omokGameRepository.deleteMember(id);
                }
                omokGameRepository.findAll().stream()
                        .filter(game -> game.getStatus() == GameStatus.PLAYING)
                        .forEach(game -> game.resignBy(game.getBlackMemberId()));
            }
        }
    }
}
