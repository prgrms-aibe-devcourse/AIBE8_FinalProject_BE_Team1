package grep.teum.domain.game.forge.service;

import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResultResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResultResponse.DuelRound;
import grep.teum.domain.game.forge.entity.Duel;
import grep.teum.domain.game.forge.entity.Duel.Fighter;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.mapper.ForgeDuelMapper;
import grep.teum.domain.game.forge.repository.DuelRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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
    private final FriendService friendService;
    private final MemberService memberService;

    // 더미와 결투: 더미는 내 대표 무기와 같은 무기로 싸우되 실력이 조금 낮고, 나는 계정 보너스만큼 더 세다.
    // 보상 배수는 무기끼리의 단계 차이로 정하므로 더미가 약하거나 보너스가 있어도 줄지 않는다
    @ForgeTransactional
    public ForgeDuelResultResponse duelWithDummy(Long memberId) {
        ForgeProfile profile = forgeProfileService.lockProfile(memberId);
        Weapon weapon = findRepresentativeWeapon(profile)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION));
        LocalDate today = forgeProfileService.today();
        profile.countDuel(today);

        int power = weapon.getPower();
        int myPower = ForgeRule.boostedPower(power, profile.getPowerBonus());
        int dummyPower = ForgeRule.dummyPower(power);
        List<DuelRound> rounds = fight(myPower, dummyPower);
        BigDecimal myScore = averageOf(rounds, DuelRound::myHit);
        BigDecimal dummyScore = averageOf(rounds, DuelRound::opponentHit);
        DuelResult result = judge(myScore, dummyScore);
        long reward = ForgeRule.duelReward(weapon.getLevel(), result, power, power);
        profile.earnGold(reward);
        profile.recordDuel(result);

        Duel duel = duelRepository.save(
                Duel.againstDummy(new Fighter(weapon, myPower, myScore, reward), dummyPower, dummyScore, result));
        return new ForgeDuelResultResponse(
                forgeDuelMapper.toResponse(duel, memberId, null),
                rounds,
                profile.getGold(),
                profile.remainingDuels(today));
    }

    // 친구와 결투: 상대가 접속해 있지 않아도 대표 무기끼리 바로 겨루고, 두 사람 모두 자기 무기 단계 기준으로 보상을 받는다.
    // 점수에는 두 사람의 계정 보너스가 붙고, 보상 배수는 더미 결투처럼 보너스를 뺀 무기끼리의 차이로 정한다
    @ForgeTransactional
    public ForgeDuelResultResponse duelWithFriend(Long memberId, Long friendId) {
        String friendNickname = getFriendNickname(memberId, friendId);
        if (!forgeProfileService.hasProfile(friendId)) {
            throw new BusinessException(ErrorCode.FORGE_OPPONENT_NO_WEAPON_EXCEPTION);
        }
        // 서로 동시에 신청해도 교착하지 않게, 누가 신청하든 id가 작은 회원부터 잠근다
        ForgeProfile lowProfile = forgeProfileService.lockProfile(Math.min(memberId, friendId));
        ForgeProfile highProfile = forgeProfileService.lockProfile(Math.max(memberId, friendId));
        ForgeProfile profile = memberId < friendId ? lowProfile : highProfile;
        ForgeProfile friendProfile = memberId < friendId ? highProfile : lowProfile;

        Weapon weapon = findRepresentativeWeapon(profile)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION));
        Weapon friendWeapon = findRepresentativeWeapon(friendProfile)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORGE_OPPONENT_NO_WEAPON_EXCEPTION));
        LocalDate today = forgeProfileService.today();
        profile.countDuel(today);

        int myPower = ForgeRule.boostedPower(weapon.getPower(), profile.getPowerBonus());
        int friendPower = ForgeRule.boostedPower(friendWeapon.getPower(), friendProfile.getPowerBonus());
        List<DuelRound> rounds = fight(myPower, friendPower);
        BigDecimal myScore = averageOf(rounds, DuelRound::myHit);
        BigDecimal friendScore = averageOf(rounds, DuelRound::opponentHit);
        DuelResult result = judge(myScore, friendScore);

        long reward = ForgeRule.duelReward(weapon.getLevel(), result, weapon.getPower(), friendWeapon.getPower());
        profile.earnGold(reward);
        profile.recordDuel(result);
        long friendReward = friendProfile.earnDefenseReward(
                ForgeRule.duelReward(
                        friendWeapon.getLevel(), result.opposite(), friendWeapon.getPower(), weapon.getPower()),
                today);
        friendProfile.recordDuel(result.opposite());

        Duel duel = duelRepository.save(Duel.againstFriend(
                new Fighter(weapon, myPower, myScore, reward),
                new Fighter(friendWeapon, friendPower, friendScore, friendReward),
                result));
        return new ForgeDuelResultResponse(
                forgeDuelMapper.toResponse(duel, memberId, friendNickname),
                rounds,
                profile.getGold(),
                profile.remainingDuels(today));
    }

    // 탈퇴한 회원도 친구 줄은 남아 있어서, 친구인지 본 뒤 탈퇴했는지도 확인한다
    private String getFriendNickname(Long memberId, Long friendId) {
        if (!friendService.existsFriendBetween(memberId, friendId)) {
            throw new BusinessException(ErrorCode.NOT_FRIEND_EXCEPTION);
        }
        return memberService.getMember(friendId).getNickname();
    }

    // 내가 신청했거나 방어한 결투 기록, 최근 것부터 20판
    public List<ForgeDuelResponse> getMyDuels(Long memberId) {
        List<Duel> duels = duelRepository.findTop20ByChallengerIdOrDefenderIdOrderByIdDesc(memberId, memberId);
        Set<Long> opponentIds = duels.stream()
                .filter(duel -> !duel.isAgainstDummy())
                .map(duel -> duel.getOpponentIdOf(memberId))
                .collect(Collectors.toSet());
        Map<Long, String> nicknames = memberService.findNicknames(opponentIds);
        return duels.stream()
                .map(duel -> forgeDuelMapper.toResponse(duel, memberId, nicknames.get(duel.getOpponentIdOf(memberId))))
                .toList();
    }

    private Optional<Weapon> findRepresentativeWeapon(ForgeProfile profile) {
        return Optional.ofNullable(profile.getRepresentativeWeaponId())
                .flatMap(weaponRepository::findById)
                .filter(Weapon::isActive);
    }

    private List<DuelRound> fight(int myPower, int opponentPower) {
        return IntStream.range(0, ForgeRule.DUEL_ROUNDS)
                .mapToObj(round -> new DuelRound(rollHit(myPower), rollHit(opponentPower)))
                .toList();
    }

    private BigDecimal averageOf(List<DuelRound> rounds, Function<DuelRound, BigDecimal> hit) {
        BigDecimal total = rounds.stream().map(hit).reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(BigDecimal.valueOf(rounds.size()), SCORE_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal rollHit(int power) {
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
