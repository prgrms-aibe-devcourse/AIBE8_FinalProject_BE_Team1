package grep.teum.domain.game.forge.mapper;

import grep.teum.domain.game.forge.dto.response.ForgeWeaponResponse;
import grep.teum.domain.game.forge.dto.response.ForgeWeaponResponse.Chances;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.service.ForgeRule;
import org.springframework.stereotype.Component;

@Component
public class ForgeWeaponMapper {

    // representativeWeaponId와 같은 무기면 대표 무기. 대표 무기가 없으면 null
    public ForgeWeaponResponse toResponse(Weapon weapon, Long representativeWeaponId) {
        boolean max = weapon.isMaxLevel();
        return new ForgeWeaponResponse(
                weapon.getId(),
                weapon.getKind(),
                weapon.getKind().getType(),
                weapon.getRarity(),
                weapon.getName(),
                weapon.getLevel(),
                weapon.getTier(),
                weapon.getPower(),
                weapon.getBestLevel(),
                weapon.getStatus(),
                max ? null : ForgeRule.enhanceCost(weapon.getRarity(), weapon.getLevel()),
                max ? null : toChances(ForgeRule.chancesAt(weapon.getRarity(), weapon.getLevel())),
                ForgeRule.sellPrice(weapon.getRarity(), weapon.getLevel()),
                weapon.isAwakenable(),
                weapon.getId().equals(representativeWeaponId),
                weapon.isLocked());
    }

    // ForgeRule.chancesAt의 순서: {성공, 유지, 하락, 파괴, 도약}
    private Chances toChances(int[] chances) {
        return new Chances(chances[0], chances[1], chances[2], chances[3], chances[4]);
    }
}
