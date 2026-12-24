package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;

import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResultResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForgeDuelServiceTest {

    // 첫 무기는 녹슨 장검 (일반 +1, 전투력 100). 결투 운은 테스트가 정한다 (내 점수, 더미 점수 순서)
    @MockitoBean
    private ForgeDice forgeDice;

    @Autowired
    private ForgeDuelService forgeDuelService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private ForgeWeaponService forgeWeaponService;

    @Autowired
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;

    @BeforeEach
    void setUp() {
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
        memberId = memberRepository
                .save(Member.createByEmail("forge-duel@test.com", "pw", "결투장인", "FORGEDUEL1"))
                .getId();
        forgeProfileService.getProfile(memberId);
    }

    private ErrorCode errorOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("BusinessException이 나야 한다");
    }

    @Test
    void 운이_더_좋으면_이기고_보상과_전적이_쌓인다() {
        given(forgeDice.rollDuelLuck()).willReturn(1.1, 0.9, 1.0, 1.0, 0.95, 1.05, 1.05, 0.95, 1.1, 1.0);

        ForgeDuelResultResponse result = forgeDuelService.duelWithDummy(memberId);

        assertThat(result.rounds()).hasSize(ForgeRule.DUEL_ROUNDS);
        assertThat(result.rounds().getFirst().myHit()).isEqualByComparingTo(new BigDecimal("110.00"));
        assertThat(result.rounds().getFirst().opponentHit()).isEqualByComparingTo(new BigDecimal("84.60"));
        ForgeDuelResponse duel = result.duel();
        assertThat(duel.result()).isEqualTo(DuelResult.WIN);
        assertThat(duel.myScore()).isEqualByComparingTo(new BigDecimal("104.00"));
        assertThat(duel.opponentScore()).isEqualByComparingTo(new BigDecimal("92.12"));
        assertThat(duel.dummy()).isTrue();
        assertThat(duel.opponentWeapon()).isNull();
        assertThat(duel.opponentPower()).isEqualTo(94);
        assertThat(duel.myWeapon().name()).isEqualTo("녹슨 장검");
        assertThat(duel.rewardGold()).isEqualTo(10_000);
        assertThat(result.gold()).isEqualTo(10_000);
        assertThat(result.remainingDuels()).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY - 1);
        ForgeProfileResponse profile = forgeProfileService.getProfile(memberId);
        assertThat(profile.duelWins()).isEqualTo(1);
        assertThat(profile.remainingDuels()).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY - 1);
    }

    @Test
    void 운이_더_나쁘면_지고_패_보상을_받는다() {
        given(forgeDice.rollDuelLuck()).willReturn(0.9, 1.1, 0.9, 1.1, 0.9, 1.1, 0.9, 1.1, 0.9, 1.1);

        ForgeDuelResultResponse result = forgeDuelService.duelWithDummy(memberId);

        assertThat(result.duel().result()).isEqualTo(DuelResult.LOSE);
        assertThat(result.duel().rewardGold()).isEqualTo(2_000);
        assertThat(forgeProfileService.getProfile(memberId).duelLosses()).isEqualTo(1);
    }

    @Test
    void 소수점_둘째_자리까지_같으면_무승부다() {
        given(forgeDice.rollDuelLuck())
                .willReturn(
                        0.940_01, 1.000_01, 0.940_01, 1.000_01, 0.940_01, 1.000_01, 0.940_01, 1.000_01, 0.940_01,
                        1.000_01); // 둘 다 94.00

        ForgeDuelResultResponse result = forgeDuelService.duelWithDummy(memberId);

        assertThat(result.duel().result()).isEqualTo(DuelResult.DRAW);
        assertThat(result.duel().myScore()).isEqualByComparingTo(result.duel().opponentScore());
        assertThat(result.duel().rewardGold()).isEqualTo(7_000);
        assertThat(forgeProfileService.getProfile(memberId).duelDraws()).isEqualTo(1);
    }

    @Test
    void 보상은_대표_무기_단계로_정한다() {
        Weapon strong = weaponRepository.save(new Weapon(memberId, WeaponKind.DAWN, Rarity.EPIC, 15));
        forgeWeaponService.changeRepresentative(memberId, strong.getId());
        given(forgeDice.rollDuelLuck()).willReturn(1.0);

        ForgeDuelResultResponse result = forgeDuelService.duelWithDummy(memberId);

        assertThat(result.duel().rewardGold()).isEqualTo(3_000_000);
        assertThat(result.duel().myWeapon().power()).isEqualTo(ForgeRule.power(Rarity.EPIC, 15));
        assertThat(result.duel().opponentPower()).isEqualTo(ForgeRule.dummyPower(ForgeRule.power(Rarity.EPIC, 15)));
    }

    @Test
    void 계정_보너스는_내_점수에만_붙고_보상_배수는_줄지_않는다() {
        ForgeProfile profile =
                forgeProfileRepository.findByMemberIdForUpdate(memberId).orElseThrow();
        for (int i = 0; i < 25; i++) {
            profile.addMasteryBonus();
        }
        given(forgeDice.rollDuelLuck()).willReturn(1.0);

        ForgeDuelResultResponse result = forgeDuelService.duelWithDummy(memberId);

        assertThat(result.duel().result()).isEqualTo(DuelResult.WIN);
        assertThat(result.duel().myWeapon().power()).isEqualTo(110);
        assertThat(result.duel().myScore()).isEqualByComparingTo(new BigDecimal("110.00"));
        assertThat(result.duel().opponentPower()).isEqualTo(94);
        assertThat(result.duel().rewardGold()).isEqualTo(10_000);
    }

    @Test
    void 하루_10번을_넘으면_409다() {
        given(forgeDice.rollDuelLuck()).willReturn(1.0);
        for (int i = 0; i < ForgeRule.DUEL_LIMIT_PER_DAY; i++) {
            forgeDuelService.duelWithDummy(memberId);
        }

        assertThat(errorOf(() -> forgeDuelService.duelWithDummy(memberId)))
                .isEqualTo(ErrorCode.FORGE_DUEL_LIMIT_EXCEPTION);
    }

    @Test
    void 대표_무기가_없으면_409고_횟수를_쓰지_않는다() {
        forgeProfileService.attend(memberId);
        given(forgeDice.rollEnhance(any(), anyInt())).willReturn(EnhanceResult.DESTROY);
        Long starterId = forgeProfileService.getProfile(memberId).representativeWeaponId();
        forgeWeaponService.enhance(memberId, starterId);

        assertThat(errorOf(() -> forgeDuelService.duelWithDummy(memberId)))
                .isEqualTo(ErrorCode.FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION);
        assertThat(forgeProfileService.getProfile(memberId).remainingDuels()).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY);
    }

    @Test
    void 결투_기록은_최근_것부터_준다() {
        given(forgeDice.rollDuelLuck()).willReturn(1.0);
        forgeDuelService.duelWithDummy(memberId);
        given(forgeDice.rollDuelLuck()).willReturn(0.9, 1.1, 0.9, 1.1, 0.9, 1.1, 0.9, 1.1, 0.9, 1.1);
        forgeDuelService.duelWithDummy(memberId);

        assertThat(forgeDuelService.getMyDuels(memberId))
                .extracting(ForgeDuelResponse::result)
                .containsExactly(DuelResult.LOSE, DuelResult.WIN);
    }
}
