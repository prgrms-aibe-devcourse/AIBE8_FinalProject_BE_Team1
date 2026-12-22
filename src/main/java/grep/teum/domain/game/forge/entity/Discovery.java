package grep.teum.domain.game.forge.entity;

import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 도감 한 칸. 회원이 어떤 무기의 몇 번째 모습(tier)을 봤는지 남긴다. (61종 x 5모습 = 305칸)
 */
@Entity
@Table(
        name = "forge_discovery",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_forge_discovery_member_kind_tier",
                        columnNames = {"member_id", "kind", "tier"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Discovery extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private WeaponKind kind;

    // 0: +1~5, 1: +6~10, 2: +11~15, 3: +16~19, 4: +20 (ForgeRule.tierOf)
    @Column(nullable = false)
    private int tier;

    public Discovery(Long memberId, WeaponKind kind, int tier) {
        this.memberId = memberId;
        this.kind = kind;
        this.tier = tier;
    }
}
