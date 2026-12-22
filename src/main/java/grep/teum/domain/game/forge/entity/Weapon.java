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

    // 단계가 바뀌면 전투력·최고 단계·단계에 오른 시각을 같이 바꾼다
    private void changeLevel(int newLevel) {
        this.level = newLevel;
        this.power = ForgeRule.power(rarity, newLevel);
        this.bestLevel = Math.max(bestLevel, newLevel);
        this.levelReachedAt = LocalDateTime.now();
    }
}
