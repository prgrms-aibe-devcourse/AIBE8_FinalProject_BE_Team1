package grep.teum.domain.block.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.block.dto.response.BlockedMemberResponse;
import grep.teum.domain.block.repository.MemberBlockRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// 동시에 들어온 차단은 요청마다 트랜잭션이 따로라 테스트에 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class MemberBlockServiceTest {

    private static final int REQUESTS = 8;

    @Autowired
    private MemberBlockService memberBlockService;

    @Autowired
    private MemberBlockRepository memberBlockRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;
    private Long otherId;
    private Long thirdId;

    @BeforeEach
    void setUp() {
        memberId = saveMember("block-a@test.com", "차단에이", "BLOCKSVC01");
        otherId = saveMember("block-c@test.com", "차단씨", "BLOCKSVC02");
        thirdId = saveMember("block-d@test.com", "차단디", "BLOCKSVC03");
    }

    @AfterEach
    void tearDown() {
        memberBlockRepository.deleteAll(memberBlockRepository.findAllByBlockerIdOrderByIdDesc(memberId));
        memberBlockRepository.deleteAll(memberBlockRepository.findAllByBlockerIdOrderByIdDesc(otherId));
        memberBlockRepository.deleteAll(memberBlockRepository.findAllByBlockerIdOrderByIdDesc(thirdId));
        memberRepository.deleteAllById(List.of(memberId, otherId, thirdId));
    }

    private Long saveMember(String email, String nickname, String friendCode) {
        return memberRepository
                .save(Member.createByEmail(email, "pw", nickname, friendCode))
                .getId();
    }

    @Test
    void 한쪽만_막아도_양쪽에서_차단_관계다() {
        assertThat(memberBlockService.existsBlockBetween(memberId, otherId)).isFalse();

        memberBlockService.createBlock(memberId, otherId);

        assertThat(memberBlockService.existsBlockBetween(memberId, otherId)).isTrue();
        assertThat(memberBlockService.existsBlockBetween(otherId, memberId)).isTrue();
    }

    @Test
    void 서로_막았으면_둘_다_풀어야_차단_관계가_끝난다() {
        memberBlockService.createBlock(memberId, otherId);
        memberBlockService.createBlock(otherId, memberId);

        memberBlockService.deleteBlock(memberId, otherId);
        assertThat(memberBlockService.existsBlockBetween(memberId, otherId)).isTrue();

        memberBlockService.deleteBlock(otherId, memberId);
        assertThat(memberBlockService.existsBlockBetween(memberId, otherId)).isFalse();
    }

    @Test
    void 다른_회원을_막았어도_막지_않은_회원과는_차단_관계가_아니다() {
        memberBlockService.createBlock(memberId, otherId);

        assertThat(memberBlockService.existsBlockBetween(memberId, thirdId)).isFalse();
        assertThat(memberBlockService.existsBlockBetween(thirdId, otherId)).isFalse();
    }

    @Test
    void 한_명을_풀어도_내_다른_차단과_남이_한_차단은_그대로다() {
        memberBlockService.createBlock(memberId, otherId);
        memberBlockService.createBlock(memberId, thirdId);
        memberBlockService.createBlock(thirdId, otherId);

        memberBlockService.deleteBlock(memberId, otherId);

        assertThat(memberBlockService.getBlockedMembers(memberId))
                .extracting(BlockedMemberResponse::memberId)
                .containsExactly(thirdId);
        assertThat(memberBlockService.getBlockedMembers(thirdId))
                .extracting(BlockedMemberResponse::memberId)
                .containsExactly(otherId);
    }

    @Test
    void 같은_차단이_동시에_들어와도_에러_없이_한_번만_새로_저장된다() throws Exception {
        List<Boolean> created = blockAtOnce();

        assertThat(created).hasSize(REQUESTS).containsOnlyOnce(true);
        assertThat(memberBlockRepository.findAllByBlockerIdOrderByIdDesc(memberId))
                .hasSize(1);
    }

    private List<Boolean> blockAtOnce() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Boolean> created = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(REQUESTS)) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return memberBlockService.createBlock(memberId, otherId);
                }));
            }
            start.countDown();
            for (Future<Boolean> result : results) {
                created.add(result.get());
            }
        }
        return created;
    }
}
