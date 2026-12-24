package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResultResponse;
import grep.teum.domain.game.forge.entity.Duel;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.mapper.ForgeDuelMapper;
import grep.teum.domain.game.forge.repository.DuelRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 결투. 친구 기능이 생기기 전까지는 더미와 겨룬다 (규칙: docs/forge/README.md 「결투」).
 *
 * <p>프로필 행을 잠그고 처리해서, 같은 회원이 동시에 여러 번 신청해도 하루 횟수를 넘지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ForgeDuelService {

    // 점수는 소수점 둘째 자리까지 남긴다. 정수로 남기면 같은 전투력끼리 무승부가 2.5~10% 나온다
    private static final int SCORE_SCALE = 2;

    private final ForgeProfileService forgeProfileService;
    private final WeaponRepository weaponRepository;
    private final DuelRepository duelRepository;
    private final ForgeDuelMapper forgeDuelMapper;
    private final ForgeDice forgeDice;

    // 더미와 결투: 더미는 내 대표 무기의 원래 전투력이다. 나는 계정 보너스만큼 더 세서, 보너스가 없으면 승률이 약 50%이고
    // 보너스가 쌓일수록 잘 이긴다. 보상 배수는 무기끼리의 단계 차이로 정하므로 보너스가 있어도 줄지 않는다
    @ForgeTransactional
    public ForgeDuelResultResponse duelWithDummy(Long memberId) {
        ForgeProfile profile = forgeProfileService.lockProfile(memberId);
        Weapon weapon = getRepresentativeWeapon(profile);
        LocalDate today = forgeProfileService.today();
        profile.countDuel(today);

        int power = weapon.getPower();
        int myPower = ForgeRule.boostedPower(power, profile.getPowerBonus());
        BigDecimal myScore = rollScore(myPower);
        BigDecimal dummyScore = rollScore(power);
        DuelResult result = judge(myScore, dummyScore);
        long reward = ForgeRule.duelReward(weapon.getLevel(), result, power, power);
        profile.earnGold(reward);
        profile.recordDuel(result);

        Duel duel =
                duelRepository.save(Duel.againstDummy(memberId, weapon, myPower, myScore, dummyScore, result, reward));
        return new ForgeDuelResultResponse(
                forgeDuelMapper.toChallengerResponse(duel), profile.getGold(), profile.remainingDuels(today));
    }

    // 내 결투 기록, 최근 것부터 20판
    public List<ForgeDuelResponse> getMyDuels(Long memberId) {
        return duelRepository.findTop20ByChallengerIdOrderByIdDesc(memberId).stream()
                .map(forgeDuelMapper::toChallengerResponse)
                .toList();
    }

    private Weapon getRepresentativeWeapon(ForgeProfile profile) {
        Long weaponId = profile.getRepresentativeWeaponId();
        if (weaponId == null) {
            throw new BusinessException(ErrorCode.FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION);
        }
        return weaponRepository
                .findById(weaponId)
                .filter(Weapon::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION));
    }

    private BigDecimal rollScore(int power) {
        return BigDecimal.valueOf(power * forgeDice.rollDuelLuck()).setScale(SCORE_SCALE, RoundingMode.HALF_UP);
    }

    // 남긴 점수끼리 비교한다. 화면에 보이는 두 점수와 결과가 늘 맞는다
    private DuelResult judge(BigDecimal myScore, BigDecimal opponentScore) {
        int compared = myScore.compareTo(opponentScore);
        if (compared > 0) {
            return DuelResult.WIN;
        }
        return compared == 0 ? DuelResult.DRAW : DuelResult.LOSE;
    }
}
