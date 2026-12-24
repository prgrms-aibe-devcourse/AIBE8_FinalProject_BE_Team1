package grep.teum.domain.friend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;

import grep.teum.domain.block.repository.MemberBlockRepository;
import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.friend.repository.FriendRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

// 트랜잭션이 겹치거나 취소되는 경우를 보므로 테스트에 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class FriendServiceTest {

    private static final String MY_CODE = "FRIENDSV01";
    private static final String OTHER_CODE = "FRIENDSV02";
    private static final int BLOCK_WAIT_MS = 500;

    @MockitoSpyBean
    private FriendService friendService;

    @Autowired
    private MemberBlockService memberBlockService;

    @Autowired
    private FriendRepository friendRepository;

    @Autowired
    private MemberBlockRepository memberBlockRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Long memberId;
    private Long otherId;

    @BeforeEach
    void setUp() {
        memberId = saveMember("friend-a@test.com", "친구에이", MY_CODE);
        otherId = saveMember("friend-b@test.com", "친구비", OTHER_CODE);
    }

    @AfterEach
    void tearDown() {
        friendRepository.deleteAll(friendRepository.findAllByMemberId(memberId));
        memberBlockRepository.deleteAll(memberBlockRepository.findAllByBlockerIdOrderByIdDesc(memberId));
        memberBlockRepository.deleteAll(memberBlockRepository.findAllByBlockerIdOrderByIdDesc(otherId));
        memberRepository.deleteAllById(List.of(memberId, otherId));
    }

    private Long saveMember(String email, String nickname, String friendCode) {
        return memberRepository
                .save(Member.createByEmail(email, "pw", nickname, friendCode))
                .getId();
    }

    @Test
    void 둘이_동시에_서로를_추가해도_한_줄만_생기고_늦은_쪽은_이미_친구로_거절된다() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Boolean> mine = executor.submit(() -> addAfter(start, memberId, OTHER_CODE));
            Future<Boolean> others = executor.submit(() -> addAfter(start, otherId, MY_CODE));
            start.countDown();

            assertThat(List.of(mine.get(), others.get())).containsExactlyInAnyOrder(true, false);
        }
        assertThat(friendRepository.findAllByMemberId(memberId)).hasSize(1);
    }

    private boolean addAfter(CountDownLatch start, Long adderId, String friendCode) throws InterruptedException {
        start.await();
        try {
            friendService.createFriend(adderId, friendCode);
            return true;
        } catch (BusinessException e) {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ALREADY_FRIEND_EXCEPTION);
            return false;
        }
    }

    @Test
    void 추가하는_중에_들어온_차단은_추가가_끝나길_기다렸다가_친구를_끊는다() throws Exception {
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<Boolean> block = transactionTemplate.execute(status -> {
                friendService.createFriend(memberId, OTHER_CODE);
                Future<Boolean> waiting = executor.submit(() -> memberBlockService.createBlock(otherId, memberId));
                assertThatThrownBy(() -> waiting.get(BLOCK_WAIT_MS, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);
                return waiting;
            });

            assertThat(block.get()).isTrue();
        }
        assertThat(friendRepository.findAllByMemberId(memberId)).isEmpty();
    }

    @Test
    void 차단하는_중에_들어온_추가는_차단이_끝나길_기다렸다가_거절된다() throws Exception {
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<?> add = transactionTemplate.execute(status -> {
                memberBlockService.createBlock(otherId, memberId);
                Future<?> waiting = executor.submit(() -> friendService.createFriend(memberId, OTHER_CODE));
                assertThatThrownBy(() -> waiting.get(BLOCK_WAIT_MS, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);
                return waiting;
            });

            assertThatThrownBy(add::get)
                    .cause()
                    .isInstanceOfSatisfying(
                            BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FRIEND_CODE_NOT_FOUND_EXCEPTION));
        }
        assertThat(friendRepository.findAllByMemberId(memberId)).isEmpty();
    }

    @Test
    void 친구를_끊지_못하면_차단도_취소된다() {
        friendService.createFriend(memberId, OTHER_CODE);
        doThrow(new IllegalStateException("친구 삭제 실패")).when(friendService).deleteFriend(anyLong(), anyLong());

        assertThatThrownBy(() -> memberBlockService.createBlock(memberId, otherId))
                .isInstanceOf(IllegalStateException.class);

        assertThat(memberBlockService.existsBlockBetween(memberId, otherId)).isFalse();
        assertThat(friendRepository.findAllByMemberId(memberId)).hasSize(1);
    }
}
