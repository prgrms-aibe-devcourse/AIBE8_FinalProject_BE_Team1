package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;

import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.repository.DiscoveryRepository;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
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
class ForgeWeaponConcurrencyTest {

    private static final int REQUESTS = 8;

    // 강화는 늘 유지(KEEP)라 매번 같은 비용이 빠진다
    @MockitoBean
    private ForgeDice forgeDice;

    @Autowired
    private ForgeWeaponService forgeWeaponService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private DiscoveryRepository discoveryRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;

    @AfterEach
    void tearDown() {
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
    void 같은_무기를_동시에_여러_번_강화해도_요청마다_비용이_한_번씩_빠진다() throws Exception {
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
        given(forgeDice.rollEnhance(any(), anyInt())).willReturn(EnhanceResult.KEEP);
        memberId = memberRepository
                .save(Member.createByEmail("forge-weapon-race@test.com", "pw", "동시강화", "FORGEWRACE"))
                .getId();
        Long weaponId = forgeProfileService.getProfile(memberId).representativeWeaponId();
        long goldBefore = forgeProfileService.attend(memberId).gold();

        ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            results.add(executor.submit(() -> {
                start.await();
                return forgeWeaponService.enhance(memberId, weaponId);
            }));
        }
        start.countDown();
        for (Future<?> result : results) {
            result.get();
        }
        executor.shutdown();

        long cost = ForgeRule.enhanceCost(Rarity.COMMON, 1);
        assertThat(forgeProfileService.getProfile(memberId).gold()).isEqualTo(goldBefore - REQUESTS * cost);
    }
}
