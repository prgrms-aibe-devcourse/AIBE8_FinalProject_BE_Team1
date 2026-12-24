package grep.teum.domain.game.forge.entity;

import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 끝난 결투 1판. 무기는 나중에 강화되거나 부서질 수 있어서, 결투 때의 무기 정보를 그대로 복사해 둔다.
 *
 * <p>친구가 없으면 더미와 겨룬다. 더미는 저장하지 않으므로 defenderId와 상대 무기 종류·희귀도·단계가 null이다.
 * 점수는 소수점 둘째 자리까지 저장하고, 저장한 점수끼리 비교해 결과를 정한다 (화면에 보이는 값과 결과가 늘 같다).
 */
@Entity
@Table(
        name = "forge_duel",
        indexes = {
            @Index(name = "idx_forge_duel_challenger", columnList = "challenger_id"),
            @Index(name = "idx_forge_duel_defender", columnList = "defender_id")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Duel extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "challenger_id", nullable = false)
    private Long challengerId;

    @Column(name = "defender_id")
    private Long defenderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private WeaponKind challengerKind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(10)")
    private Rarity challengerRarity;

    @Column(nullable = false)
    private int challengerLevel;

    @Column(nullable = false)
    private int challengerPower;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private WeaponKind defenderKind;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(10)")
    private Rarity defenderRarity;

    private Integer defenderLevel;

    // 더미는 신청한 쪽 무기의 원래 전투력 (계정 보너스는 빠진다)
    @Column(nullable = false)
    private int defenderPower;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal challengerScore;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal defenderScore;

    // 신청한 쪽 기준
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(10)")
    private DuelResult result;

    // 보상 규칙이 바뀌어도 기록은 그때 받은 값 그대로 남는다
    @Column(nullable = false)
    private long challengerRewardGold;

    // 더미면 null, 방어 보상을 하루 10번 넘게 받았으면 0
    private Long defenderRewardGold;

    // 더미와의 결투. 더미는 저장하지 않으므로 상대 회원·무기 칸은 비우고 전투력만 남긴다
    public static Duel againstDummy(
            Long challengerId,
            Weapon weapon,
            int challengerPower,
            BigDecimal challengerScore,
            BigDecimal dummyScore,
            DuelResult result,
            long rewardGold) {
        Duel duel = new Duel();
        duel.challengerId = challengerId;
        duel.challengerKind = weapon.getKind();
        duel.challengerRarity = weapon.getRarity();
        duel.challengerLevel = weapon.getLevel();
        duel.challengerPower = challengerPower;
        duel.defenderPower = weapon.getPower();
        duel.challengerScore = challengerScore;
        duel.defenderScore = dummyScore;
        duel.result = result;
        duel.challengerRewardGold = rewardGold;
        return duel;
    }

    public static Duel againstFriend(Fighter challenger, Fighter defender, DuelResult result) {
        Duel duel = new Duel();
        duel.challengerId = challenger.weapon().getMemberId();
        duel.challengerKind = challenger.weapon().getKind();
        duel.challengerRarity = challenger.weapon().getRarity();
        duel.challengerLevel = challenger.weapon().getLevel();
        duel.challengerPower = challenger.power();
        duel.challengerScore = challenger.score();
        duel.challengerRewardGold = challenger.rewardGold();
        duel.defenderId = defender.weapon().getMemberId();
        duel.defenderKind = defender.weapon().getKind();
        duel.defenderRarity = defender.weapon().getRarity();
        duel.defenderLevel = defender.weapon().getLevel();
        duel.defenderPower = defender.power();
        duel.defenderScore = defender.score();
        duel.defenderRewardGold = defender.rewardGold();
        duel.result = result;
        return duel;
    }

    // 친구 결투의 한쪽. power는 계정 보너스를 더한 전투력, rewardGold는 실제로 받은 골드
    public record Fighter(Weapon weapon, int power, BigDecimal score, long rewardGold) {}

    public boolean isDefendedBy(Long memberId) {
        return memberId.equals(defenderId);
    }

    // 더미와 겨뤘으면 null
    public Long getOpponentIdOf(Long memberId) {
        return isDefendedBy(memberId) ? challengerId : defenderId;
    }

    public boolean isAgainstDummy() {
        return defenderId == null;
    }
}
