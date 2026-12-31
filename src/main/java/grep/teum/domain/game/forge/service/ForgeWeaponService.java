package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.dto.response.ForgeEnhanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeSellResponse;
import grep.teum.domain.game.forge.dto.response.ForgeWeaponResponse;
import grep.teum.domain.game.forge.dto.response.ForgeWeaponResultResponse;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import grep.teum.domain.game.forge.mapper.ForgeWeaponMapper;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 무기고: 무기 목록·만들기·강화·각성·팔기·잠금·대표 무기, 추억의 서고.
 *
 * <p>골드나 무기를 바꾸는 메서드는 모두 ForgeProfileService.lockProfile로 시작한다. 같은 무기를 빠르게 두 번 강화해도
 * 한 번씩 차례로 처리되어 골드가 한 번씩만 빠진다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ForgeWeaponService {

    private final ForgeProfileService forgeProfileService;
    private final ForgeDiscoveryService forgeDiscoveryService;
    private final WeaponRepository weaponRepository;
    private final ForgeWeaponMapper forgeWeaponMapper;
    private final ForgeDice forgeDice;

    // 처음 온 회원이 무기 목록부터 불러도 첫 무기가 보이도록 프로필을 먼저 준비한다
    @ForgeTransactional
    public List<ForgeWeaponResponse> getMyWeapons(Long memberId) {
        Long representativeId = forgeProfileService.lockProfile(memberId).getRepresentativeWeaponId();
        return weaponRepository.findAllByMemberIdAndStatusOrderByIdAsc(memberId, WeaponStatus.ACTIVE).stream()
                .map(weapon -> forgeWeaponMapper.toResponse(weapon, representativeId))
                .toList();
    }

    // 추억의 서고: 부서지거나 각성해서 무기고에서 사라진 무기
    public List<ForgeWeaponResponse> getMemories(Long memberId) {
        return weaponRepository
                .findAllByMemberIdAndStatusNotOrderByUpdatedAtDesc(memberId, WeaponStatus.ACTIVE)
                .stream()
                .map(weapon -> forgeWeaponMapper.toResponse(weapon, null))
                .toList();
    }

    // 무기 만들기: 희귀도와 종류를 서버에서 뽑는다. 대표 무기가 없으면 새 무기가 대표 무기가 된다
    @ForgeTransactional
    public ForgeWeaponResultResponse forge(Long memberId) {
        ForgeProfile profile = forgeProfileService.lockProfile(memberId);
        if (weaponRepository.countByMemberIdAndStatus(memberId, WeaponStatus.ACTIVE) >= ForgeRule.WEAPON_LIMIT) {
            throw new BusinessException(ErrorCode.FORGE_WEAPON_LIMIT_EXCEPTION);
        }
        profile.spendGold(ForgeRule.FORGE_COST);

        Rarity rarity = forgeDice.rollRarity();
        Weapon weapon =
                weaponRepository.save(new Weapon(memberId, forgeDice.rollKind(rarity), rarity, ForgeRule.MIN_LEVEL));
        if (profile.getRepresentativeWeaponId() == null) {
            profile.changeRepresentative(weapon.getId());
        }
        boolean newDiscovery = forgeDiscoveryService.discover(weapon);
        return new ForgeWeaponResultResponse(
                forgeWeaponMapper.toResponse(weapon, profile.getRepresentativeWeaponId()),
                profile.getGold(),
                newDiscovery);
    }

    // 강화: 비용은 결과와 상관없이 낸다. 새 모습(+6·+11·+16·+20)에 오르면 도감에 남긴다.
    // +20이 되면 잠근다 (어렵게 만든 무기를 실수로 팔지 않게)
    // 일반 무기를 종류마다 처음 +20으로 만들면(도감의 +20 칸이 처음 채워지면) 계정 전투력 보너스가 오른다
    @ForgeTransactional
    public ForgeEnhanceResponse enhance(Long memberId, Long weaponId) {
        ForgeProfile profile = forgeProfileService.lockProfile(memberId);
        Weapon weapon = getActiveWeapon(memberId, weaponId);
        if (weapon.isMaxLevel()) {
            throw new BusinessException(ErrorCode.FORGE_WEAPON_MAX_LEVEL_EXCEPTION);
        }
        profile.spendGold(ForgeRule.enhanceCost(weapon.getRarity(), weapon.getLevel()));

        int tierBefore = weapon.getTier();
        EnhanceResult result = forgeDice.rollEnhance(weapon.getRarity(), weapon.getLevel());
        switch (result) {
            case SUCCESS -> weapon.levelUp();
            case JUMP -> weapon.levelJump();
            case KEEP -> {}
            case DOWN -> weapon.levelDown();
            case DESTROY -> destroy(profile, weapon);
        }
        if (weapon.isMaxLevel()) {
            weapon.lock();
        }

        boolean tierChanged = weapon.getTier() > tierBefore;
        boolean newDiscovery = tierChanged && forgeDiscoveryService.discover(weapon);
        if (newDiscovery && weapon.isMaxLevel() && weapon.getRarity() == Rarity.COMMON) {
            profile.addMasteryBonus();
        }
        return new ForgeEnhanceResponse(
                result,
                forgeWeaponMapper.toResponse(weapon, profile.getRepresentativeWeaponId()),
                profile.getGold(),
                tierChanged,
                newDiscovery);
    }

    // 각성: +20 무기를 같은 종류의 다음 희귀도 무기로 바꾼다 (일반·희귀 → 에픽, 에픽 → 레전더리). 원래 무기는 추억의 서고로 간다.
    // 잠근 무기였으면 새 무기도 잠근다 (아끼던 무기가 각성하자마자 풀려서 팔리지 않게)
    @ForgeTransactional
    public ForgeWeaponResultResponse awaken(Long memberId, Long weaponId) {
        ForgeProfile profile = forgeProfileService.lockProfile(memberId);
        Weapon weapon = getActiveWeapon(memberId, weaponId);
        if (!weapon.isAwakenable()) {
            throw new BusinessException(ErrorCode.FORGE_WEAPON_NOT_AWAKENABLE_EXCEPTION);
        }

        weapon.markAwakened();
        Rarity nextRarity = weapon.getRarity().awakenRarity();
        WeaponKind nextKind = forgeDice.rollKind(weapon.getKind().getType(), nextRarity);
        Weapon awakened = weaponRepository.save(
                new Weapon(memberId, nextKind, nextRarity, weapon.getRarity().getAwakenLevel()));
        if (weapon.isLocked()) {
            awakened.lock();
        }
        if (weapon.getId().equals(profile.getRepresentativeWeaponId())) {
            profile.changeRepresentative(awakened.getId());
        }
        boolean newDiscovery = forgeDiscoveryService.discover(awakened);
        return new ForgeWeaponResultResponse(
                forgeWeaponMapper.toResponse(awakened, profile.getRepresentativeWeaponId()),
                profile.getGold(),
                newDiscovery);
    }

    // 팔기: 단계와 상관없이, 대표 무기도 팔 수 있다. 잠근 무기만 못 판다. 무기 행을 지운다 (추억의 서고에도 남지 않는다)
    @ForgeTransactional
    public ForgeSellResponse sell(Long memberId, Long weaponId) {
        ForgeProfile profile = forgeProfileService.lockProfile(memberId);
        Weapon weapon = getActiveWeapon(memberId, weaponId);
        if (weapon.isLocked()) {
            throw new BusinessException(ErrorCode.FORGE_WEAPON_LOCKED_EXCEPTION);
        }
        long price = ForgeRule.sellPrice(weapon.getRarity(), weapon.getLevel());
        replaceRepresentative(profile, weapon);
        weaponRepository.delete(weapon);
        profile.earnGold(price);
        return new ForgeSellResponse(price, profile.getGold());
    }

    // 잠금도 프로필을 먼저 잠근다: 같은 순간에 온 팔기 요청과 차례로 처리된다. 이미 잠근 무기를 또 잠가도 그대로다
    @ForgeTransactional
    public void lock(Long memberId, Long weaponId) {
        forgeProfileService.lockProfile(memberId);
        getActiveWeapon(memberId, weaponId).lock();
    }

    @ForgeTransactional
    public void unlock(Long memberId, Long weaponId) {
        forgeProfileService.lockProfile(memberId);
        getActiveWeapon(memberId, weaponId).unlock();
    }

    @ForgeTransactional
    public void changeRepresentative(Long memberId, Long weaponId) {
        ForgeProfile profile = forgeProfileService.lockProfile(memberId);
        Weapon weapon = getActiveWeapon(memberId, weaponId);
        profile.changeRepresentative(weapon.getId());
    }

    private void destroy(ForgeProfile profile, Weapon weapon) {
        replaceRepresentative(profile, weapon);
        weapon.destroy();
    }

    // 사라질 무기가 대표 무기면 남은 무기 중 가장 센 것으로 바꾼다. 남은 무기가 없으면 대표 무기도 없다
    private void replaceRepresentative(ForgeProfile profile, Weapon leaving) {
        if (!leaving.getId().equals(profile.getRepresentativeWeaponId())) {
            return;
        }
        Long nextId =
                weaponRepository
                        .findAllByMemberIdAndStatusOrderByPowerDescIdAsc(profile.getMemberId(), WeaponStatus.ACTIVE)
                        .stream()
                        .map(Weapon::getId)
                        .filter(id -> !id.equals(leaving.getId()))
                        .findFirst()
                        .orElse(null);
        profile.changeRepresentative(nextId);
    }

    // 내 무기 중 무기고에 있는 것. 남의 무기, 부서졌거나 각성한 무기는 없는 것으로 본다
    private Weapon getActiveWeapon(Long memberId, Long weaponId) {
        return weaponRepository
                .findById(weaponId)
                .filter(weapon -> weapon.isOwnedBy(memberId) && weapon.isActive())
                .orElseThrow(() -> new BusinessException(ErrorCode.FORGE_WEAPON_NOT_FOUND_EXCEPTION));
    }
}
