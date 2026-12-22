package grep.teum.domain.game.forge.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 무기 종류. 같은 종류끼리 에픽 하나를 나눠 갖는다 (일반·희귀 +20을 각성하면 같은 종류의 에픽이 된다).
 */
@Getter
@RequiredArgsConstructor
public enum WeaponType {
    SWORD("검"),
    AXE("도끼"),
    STAFF("지팡이");

    private final String label;
}
