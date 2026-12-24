package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.dto.response.ForgeAttendanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.mapper.ForgeProfileMapper;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.service.MemberService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 대장간 정보와 출석.
 *
 * <p>골드가 오가는 메서드는 모두 {@link #lockProfile}로 시작하고 {@link ForgeTransactional}을 붙인다. 같은 회원의
 * 요청이 동시에 와도 하나씩, 앞 요청이 바꾼 값을 보고 처리된다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ForgeProfileService {

    // 출석·결투 횟수의 "하루"는 한국 시간 자정에 바뀐다
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final ForgeProfileRepository forgeProfileRepository;
    private final ForgeProfileCreator forgeProfileCreator;
    private final WeaponRepository weaponRepository;
    private final ForgeDiscoveryService forgeDiscoveryService;
    private final ForgeProfileMapper forgeProfileMapper;
    private final ForgeDice forgeDice;
    private final MemberService memberService;

    // 처음 온 회원이면 프로필과 첫 무기를 만든 뒤 보여 준다
    @ForgeTransactional
    public ForgeProfileResponse getProfile(Long memberId) {
        ForgeProfile profile = lockProfile(memberId);
        String nickname = memberService.findNicknames(List.of(memberId)).get(memberId);
        return forgeProfileMapper.toResponse(profile, nickname, today());
    }

    @ForgeTransactional
    public ForgeAttendanceResponse attend(Long memberId) {
        ForgeProfile profile = lockProfile(memberId);
        long reward = profile.attend(today());
        return new ForgeAttendanceResponse(reward, profile.getAttendanceStreak(), profile.getGold());
    }

    // 회원의 프로필 행을 잠그고 돌려준다. 처음 온 회원이면 빈 프로필과 첫 무기를 만든다.
    // 없는 행을 먼저 잠그면(select … for update) 그 자리가 잠겨 프로필을 만드는 insert가 기다리게 되므로,
    // 잠그지 않는 조회로 있는지 보고, 없으면 만든 뒤에 잠근다.
    // 도감이 비어 있으면 처음 온 것이다 (첫 무기를 받을 때 한 칸이 채워지고, 무기를 팔거나 부숴도 지워지지 않는다)
    @ForgeTransactional
    public ForgeProfile lockProfile(Long memberId) {
        if (!forgeProfileRepository.existsByMemberId(memberId)) {
            createProfile(memberId);
        }
        ForgeProfile profile =
                forgeProfileRepository.findByMemberIdForUpdate(memberId).orElseThrow();
        if (profile.getRepresentativeWeaponId() == null && !forgeDiscoveryService.hasDiscovered(memberId)) {
            giveStarterWeapon(profile);
        }
        return profile;
    }

    // 대장간에 온 적이 있는지. 온 적 없는 회원을 lockProfile로 잠그면 프로필과 첫 무기가 생기므로 먼저 확인한다
    boolean hasProfile(Long memberId) {
        return forgeProfileRepository.existsByMemberId(memberId);
    }

    private void createProfile(Long memberId) {
        try {
            forgeProfileCreator.create(memberId);
        } catch (DataIntegrityViolationException alreadyCreated) {
            // 동시에 온 같은 회원의 다른 요청이 먼저 만들었다. 그 행을 쓴다
        }
    }

    // 첫 무기: +1 일반 무기, 종류는 무작위. 대표 무기로 정하고 도감에 지금 모습을 남긴다
    private void giveStarterWeapon(ForgeProfile profile) {
        Long memberId = profile.getMemberId();
        Weapon starter = weaponRepository.save(
                new Weapon(memberId, forgeDice.rollKind(Rarity.COMMON), Rarity.COMMON, ForgeRule.MIN_LEVEL));
        profile.changeRepresentative(starter.getId());
        forgeDiscoveryService.discover(starter);
    }

    LocalDate today() {
        return LocalDate.now(SEOUL);
    }
}
