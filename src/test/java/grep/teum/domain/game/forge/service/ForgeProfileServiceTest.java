package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.game.forge.dto.response.ForgeAttendanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.entity.Discovery;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import grep.teum.domain.game.forge.repository.DiscoveryRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForgeProfileServiceTest {

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private DiscoveryRepository discoveryRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = memberRepository
                .save(Member.createByEmail("forge-me@test.com", "pw", "대장장이", "FORGE00001"))
                .getId();
    }

    private List<Weapon> weaponsOf(Long memberId) {
        return weaponRepository.findAll().stream()
                .filter(weapon -> weapon.getMemberId().equals(memberId))
                .toList();
    }

    @Test
    void 처음_오면_골드_0_출석_전이고_첫_무기를_대표_무기로_받는다() {
        ForgeProfileResponse profile = forgeProfileService.getProfile(memberId);

        List<Weapon> weapons = weaponsOf(memberId);
        assertThat(weapons).hasSize(1);
        Weapon starter = weapons.getFirst();
        assertThat(starter.getRarity()).isEqualTo(Rarity.COMMON);
        assertThat(starter.getLevel()).isEqualTo(ForgeRule.MIN_LEVEL);
        assertThat(starter.getPower()).isEqualTo(Rarity.COMMON.getBasePower());
        assertThat(starter.getStatus()).isEqualTo(WeaponStatus.ACTIVE);
        assertThat(starter.getKind().getRarity()).isEqualTo(Rarity.COMMON);
        assertThat(profile)
                .isEqualTo(new ForgeProfileResponse(
                        "대장장이", 0, false, 0, starter.getId(), 0, 0, 0, ForgeRule.DUEL_LIMIT_PER_DAY, 0));
    }

    @Test
    void 첫_무기의_지금_모습이_도감에_남는다() {
        forgeProfileService.getProfile(memberId);

        Weapon starter = weaponsOf(memberId).getFirst();
        List<Discovery> discoveries = discoveryRepository.findAll().stream()
                .filter(discovery -> discovery.getMemberId().equals(memberId))
                .toList();
        assertThat(discoveries).singleElement().satisfies(discovery -> {
            assertThat(discovery.getKind()).isEqualTo(starter.getKind());
            assertThat(discovery.getTier()).isZero();
        });
    }

    @Test
    void 다시_와도_첫_무기를_또_주지_않는다() {
        Long firstWeaponId = forgeProfileService.getProfile(memberId).representativeWeaponId();

        ForgeProfileResponse again = forgeProfileService.getProfile(memberId);

        assertThat(weaponsOf(memberId)).hasSize(1);
        assertThat(again.representativeWeaponId()).isEqualTo(firstWeaponId);
    }

    @Test
    void 출석하면_골드를_받고_오늘_출석한_것으로_보인다() {
        ForgeAttendanceResponse attendance = forgeProfileService.attend(memberId);

        assertThat(attendance).isEqualTo(new ForgeAttendanceResponse(200_000, 1, 200_000));
        ForgeProfileResponse profile = forgeProfileService.getProfile(memberId);
        assertThat(profile.attendedToday()).isTrue();
        assertThat(profile.gold()).isEqualTo(200_000);
    }

    @Test
    void 처음_와서_바로_출석해도_첫_무기를_받는다() {
        forgeProfileService.attend(memberId);

        assertThat(weaponsOf(memberId)).hasSize(1);
    }

    @Test
    void 오늘_두_번_출석하면_409다() {
        forgeProfileService.attend(memberId);

        assertThatThrownBy(() -> forgeProfileService.attend(memberId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.FORGE_ALREADY_ATTENDED_EXCEPTION);
    }
}
