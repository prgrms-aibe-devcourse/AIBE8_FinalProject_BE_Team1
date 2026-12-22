package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;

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

// 여러 요청이 각자 트랜잭션으로 동시에 들어오는 경우라 테스트에 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class ForgeProfileConcurrencyTest {

    private static final int REQUESTS = 8;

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

    // 요청 REQUESTS개를 한꺼번에 출발시키고, 성공한 수를 센다
    private int runAtOnce(Runnable request) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < REQUESTS; i++) {
            results.add(executor.submit(() -> {
                start.await();
                try {
                    request.run();
                    return true;
                } catch (RuntimeException e) {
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
        return successCount;
    }

    private Long saveMember() {
        return memberRepository
                .save(Member.createByEmail("forge-race@test.com", "pw", "동시대장", "FORGERACE1"))
                .getId();
    }

    @Test
    void 같은_회원이_동시에_처음_와도_프로필과_첫_무기는_하나씩만_생긴다() throws Exception {
        memberId = saveMember();

        int successCount = runAtOnce(() -> forgeProfileService.getProfile(memberId));

        assertThat(successCount).isEqualTo(REQUESTS);
        assertThat(forgeProfileRepository.findAll())
                .filteredOn(profile -> profile.getMemberId().equals(memberId))
                .hasSize(1);
        assertThat(weaponRepository.findAll())
                .filteredOn(weapon -> weapon.getMemberId().equals(memberId))
                .hasSize(1);
    }

    @Test
    void 출석을_동시에_여러_번_눌러도_한_번만_받는다() throws Exception {
        memberId = saveMember();
        forgeProfileService.getProfile(memberId);

        int successCount = runAtOnce(() -> forgeProfileService.attend(memberId));

        assertThat(successCount).isEqualTo(1);
        assertThat(forgeProfileRepository.findAll())
                .filteredOn(profile -> profile.getMemberId().equals(memberId))
                .singleElement()
                .satisfies(profile -> assertThat(profile.getGold()).isEqualTo(ForgeRule.ATTENDANCE_GOLD));
    }
}
