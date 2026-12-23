package grep.teum.domain.game.forge.enums;

public enum EnhanceResult {
    SUCCESS, // 한 단계 오름
    JUMP, // 도약, 한 번에 두 단계 오름
    KEEP, // 실패, 단계 그대로
    DOWN, // 실패, 한 단계 내려감
    DESTROY // 실패, 무기가 부서짐
}
