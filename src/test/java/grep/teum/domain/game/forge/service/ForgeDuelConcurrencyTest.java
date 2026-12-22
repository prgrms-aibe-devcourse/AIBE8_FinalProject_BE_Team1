package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.repository.DiscoveryRepository;
import grep.teum.domain.game.forge.repository.DuelRepository;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// 여러 요청이 각자 트랜잭션으로 동시에 들어오는 경우라 테스트에 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class ForgeDuelConcurrencyTest {

    private static final int REQUESTS = 12;

    @MockitoBean
    private ForgeDice forgeDice;

    @Autowired
    private ForgeDuelService forgeDuelService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private DiscoveryRepository discoveryRepository;

    @Autowired
    private DuelRepository duelRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;

    @AfterEach
    void tearDown() {
        duelRepository.deleteAll(duelRepository.findAll().stream()
                .filter(duel -> duel.getChallengerId().equals(memberId))
                .toList());
        discoveryRepository.deleteAll(discoveryRepository.findAll().stream()
                .filter(discovery -> discovery.getMemberId().equals(memberId))
                .toList());
        weaponRepository.deleteAll(weaponRepository.findAll().stream()
                .filter(weapon -> weapon.getMemberId().equals(memberId))
                .toList());
        forgeProfileRepository.deleteAll(forgeProfileRepository.findAll().stream()
                .filter(profile -> profile.getMemberId().equals(memberId))
                .toList());
        memberRepository.deleteById(memberId);
    }

    @Test
    void 동시에_12번_신청해도_하루_10번만_결투한다() throws Exception {
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
        given(forgeDice.rollDuelLuck()).willReturn(1.0);
        memberId = memberRepository
                .save(Member.createByEmail("forge-duel-race@test.com", "pw", "동시결투", "FORGEDRACE"))
                .getId();
        forgeProfileService.getProfile(memberId);

        ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            results.add(executor.submit(() -> {
                start.await();
                try {
                    forgeDuelService.duelWithDummy(memberId);
                    return true;
                } catch (BusinessException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        int successCount = 0;
        for (Future<Boolean> result : results) {
            successCount += result.get() ? 1 : 0;
        }
        executor.shutdown();

        assertThat(successCount).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY);
        assertThat(forgeDuelService.getMyDuels(memberId)).hasSize(ForgeRule.DUEL_LIMIT_PER_DAY);
        assertThat(forgeProfileService.getProfile(memberId).remainingDuels()).isZero();
    }
}
