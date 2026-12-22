package grep.teum.domain.game.forge.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 무기 종류. 각성하면 같은 종류의 더 높은 희귀도 무기가 된다.
 */
@Getter
@RequiredArgsConstructor
public enum WeaponType {
    SWORD("검"),
    AXE("도끼"),
    STAFF("지팡이"),
    BOW("활"),
    DAGGER("단검");

    private final String label;
}
