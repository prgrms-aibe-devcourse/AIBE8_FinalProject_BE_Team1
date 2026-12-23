package grep.teum.domain.game.forge.entity;

import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import grep.teum.domain.game.forge.service.ForgeRule;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원이 가진 무기 1자루. 부서지거나 각성한 무기도 지우지 않고 추억의 서고에 남긴다 (status).
 *
 * <p>power는 rarity·level로 계산할 수 있지만, 랭킹을 DB에서 바로 정렬하려고 같이 저장한다.
 */
@Entity
@Table(name = "forge_weapon", indexes = @Index(name = "idx_forge_weapon_member", columnList = "member_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Weapon extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private WeaponKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(10)")
    private Rarity rarity;

    @Column(nullable = false)
    private int level;

    @Column(nullable = false)
    private int power;

    @Column(nullable = false)
    private int bestLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(10)")
    private WeaponStatus status;

    // 잠근 무기는 팔 수 없다 (실수로 팔지 않게). 강화·각성은 그대로 할 수 있다
    @Column(nullable = false)
    private boolean locked;

    // 지금 단계에 오른 시각. 랭킹에서 전투력이 같으면 먼저 오른 무기가 위
    @Column(nullable = false)
    private LocalDateTime levelReachedAt;

    public Weapon(Long memberId, WeaponKind kind, Rarity rarity, int level) {
        this.memberId = memberId;
        this.kind = kind;
        this.rarity = rarity;
        this.status = WeaponStatus.ACTIVE;
        changeLevel(level);
    }

    public boolean isActive() {
        return status == WeaponStatus.ACTIVE;
    }

    public boolean isMaxLevel() {
        return level >= ForgeRule.MAX_LEVEL;
    }

    public boolean isOwnedBy(Long memberId) {
        return this.memberId.equals(memberId);
    }

    // +20 무기를 같은 종류의 다음 희귀도로 각성할 수 있다 (일반·희귀 → 에픽 → 레전더리)
    public boolean isAwakenable() {
        return isActive() && isMaxLevel() && rarity.awakenRarity() != null;
    }

    // 5단계마다 바뀌는 이름 (예: +6 "여행자의 장검")
    public String getName() {
        return kind.nameAt(level);
    }

    // 모습 번호. 0: +1~5, 1: +6~10, 2: +11~15, 3: +16~19, 4: +20
    public int getTier() {
        return ForgeRule.tierOf(level);
    }

    public void levelUp() {
        changeLevel(level + 1);
    }

    // 도약: 한 번에 두 단계
    public void levelJump() {
        changeLevel(level + 2);
    }

    // 하락은 +10부터만 나와서 +1 밑으로 내려가지 않는다
    public void levelDown() {
        changeLevel(level - 1);
    }

    public void lock() {
        this.locked = true;
    }

    public void unlock() {
        this.locked = false;
    }

    public void destroy() {
        this.status = WeaponStatus.DESTROYED;
    }

    public void markAwakened() {
        this.status = WeaponStatus.AWAKENED;
    }

    // 단계가 바뀌면 전투력·최고 단계·단계에 오른 시각을 같이 바꾼다
    private void changeLevel(int newLevel) {
        this.level = newLevel;
        this.power = ForgeRule.power(rarity, newLevel);
        this.bestLevel = Math.max(bestLevel, newLevel);
        this.levelReachedAt = LocalDateTime.now();
    }
}
