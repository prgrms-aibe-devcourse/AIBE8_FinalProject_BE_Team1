package grep.teum.domain.game.forge.entity;

import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원 한 명의 대장간 정보: 골드, 출석, 대표 무기, 결투 전적과 하루 횟수.
 *
 * <p>회원 테이블에 게임 값을 섞지 않으려고 따로 둔다. 회원은 member 도메인 데이터라 id만 둔다.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_forge_profile_member", columnNames = "member_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ForgeProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(nullable = false)
    private long gold;

    private LocalDate lastAttendanceDate;

    @Column(nullable = false)
    private int attendanceStreak;

    // 결투와 랭킹에 쓰는 무기
    private Long representativeWeaponId;

    // 신청한 결투와 방어한 결투를 합친 전적
    @Column(nullable = false)
    private int duelWinCount;

    @Column(nullable = false)
    private int duelDrawCount;

    @Column(nullable = false)
    private int duelLoseCount;

    // 오늘 결투를 신청한 횟수. 날짜가 바뀌면 0부터 다시 센다
    private LocalDate duelCountDate;

    @Column(nullable = false)
    private int duelCountToday;

    // 오늘 방어해서 보상을 받은 횟수. 넘으면 결투는 되지만 방어 보상은 0
    private LocalDate defenseRewardDate;

    @Column(nullable = false)
    private int defenseRewardToday;
}
