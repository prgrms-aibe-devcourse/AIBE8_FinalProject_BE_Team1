package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.friend.repository.FriendRepository;
import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.repository.DiscoveryRepository;
import grep.teum.domain.game.forge.repository.DuelRepository;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// 서로 동시에 신청하면 두 프로필을 함께 잠근다. 요청마다 따로 커밋해야 해서 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class ForgeMutualDuelTest {

    private static final int DUELS_PER_MEMBER = 4;

    @Autowired
    private ForgeDuelService forgeDuelService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private FriendService friendService;

    @Autowired
    private FriendRepository friendRepository;

    @Autowired
    private DuelRepository duelRepository;

    @Autowired
    private DiscoveryRepository discoveryRepository;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private MemberRepository memberRepository;

    private List<Long> memberIds;

    @BeforeEach
    void setUp() {
        memberIds = List.of(
                saveMember("forge-mutual-a@test.com", "서로장인A", "FORGEMUT01"),
                saveMember("forge-mutual-b@test.com", "서로장인B", "FORGEMUT02"));
        friendService.createFriend(memberIds.getFirst(), "FORGEMUT02");
        memberIds.forEach(forgeProfileService::getProfile);
    }

    private Long saveMember(String email, String nickname, String friendCode) {
        return memberRepository
                .save(Member.createByEmail(email, "pw", nickname, friendCode))
                .getId();
    }

    @AfterEach
    void tearDown() {
        duelRepository.deleteAll(duelRepository.findAll().stream()
                .filter(duel -> memberIds.contains(duel.getChallengerId()))
                .toList());
        discoveryRepository.deleteAll(discoveryRepository.findAll().stream()
                .filter(discovery -> memberIds.contains(discovery.getMemberId()))
                .toList());
        weaponRepository.deleteAll(weaponRepository.findAll().stream()
                .filter(weapon -> memberIds.contains(weapon.getMemberId()))
                .toList());
        forgeProfileRepository.deleteAll(forgeProfileRepository.findAll().stream()
                .filter(profile -> memberIds.contains(profile.getMemberId()))
                .toList());
        friendRepository.deleteAll(friendRepository.findAllByMemberId(memberIds.getFirst()));
        memberRepository.deleteAllById(memberIds);
    }

    @Test
    void 서로_동시에_신청해도_모두_처리되고_골드와_횟수가_기록과_맞는다() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(DUELS_PER_MEMBER * 2)) {
            List<Future<?>> duels = new ArrayList<>();
            for (int i = 0; i < DUELS_PER_MEMBER; i++) {
                duels.add(executor.submit(() -> duelAfter(start, memberIds.getFirst(), memberIds.getLast())));
                duels.add(executor.submit(() -> duelAfter(start, memberIds.getLast(), memberIds.getFirst())));
            }
            start.countDown();
            for (Future<?> duel : duels) {
                duel.get();
            }
        }

        for (Long memberId : memberIds) {
            List<ForgeDuelResponse> records = forgeDuelService.getMyDuels(memberId);
            ForgeProfileResponse profile = forgeProfileService.getProfile(memberId);
            assertThat(records).hasSize(DUELS_PER_MEMBER * 2);
            assertThat(profile.remainingDuels()).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY - DUELS_PER_MEMBER);
            assertThat(profile.gold())
                    .isEqualTo(records.stream()
                            .mapToLong(ForgeDuelResponse::rewardGold)
                            .sum());
        }
    }

    private Void duelAfter(CountDownLatch start, Long challengerId, Long defenderId) throws InterruptedException {
        start.await();
        forgeDuelService.duelWithFriend(challengerId, defenderId);
        return null;
    }
}
