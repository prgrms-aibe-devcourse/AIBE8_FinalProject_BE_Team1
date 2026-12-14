package com.readme.domain.member.entity;

import com.readme.domain.member.enums.MemberRole;
import com.readme.domain.member.enums.SignInMethod;
import com.readme.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이메일 가입 회원과 구글 로그인 회원을 한 테이블에 저장한다. 탈퇴는 소프트 삭제(deletedAt)다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    private static final int LOCK_THRESHOLD = 5;
    private static final Duration FIRST_LOCK_DURATION = Duration.ofMinutes(10);
    private static final Duration NEXT_LOCK_DURATION = Duration.ofMinutes(30);
    // 회원·계정 정책: 탈퇴 후 2주 안에는 복구할 수 있고, 같은 이메일로 다시 가입할 수 없다
    public static final Duration WITHDRAWAL_GRACE_PERIOD = Duration.ofDays(14);
    // 회원·계정 정책: 닉네임은 일주일에 한 번 바꿀 수 있다
    private static final Duration NICKNAME_CHANGE_INTERVAL = Duration.ofDays(7);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 탈퇴 2주 뒤 NULL로 비운다
    @Column(unique = true)
    private String email;

    // 구글로만 가입하면 NULL
    private String password;

    // 탈퇴 2주 뒤 NULL로 비운다
    @Column(length = 10, unique = true)
    private String nickname;

    // 닉네임은 일주일에 한 번만 바꿀 수 있다
    private LocalDateTime nicknameUpdatedAt;

    // 구글을 연결하지 않았으면 NULL
    @Column(unique = true)
    private String googleId;

    @Column(length = 10, nullable = false, unique = true)
    private String friendCode;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private MemberRole role;

    @Column(nullable = false)
    private int loginFailCount;

    private LocalDateTime lockedUntil;

    // 탈퇴 시각. 2주 안에는 이 값을 지우면 복구된다
    private LocalDateTime deletedAt;

    private Member(String email, String password, String nickname, String googleId, String friendCode) {
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.googleId = googleId;
        this.friendCode = friendCode;
        this.role = MemberRole.USER;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    // 가입 방식. 구글로 가입한 회원만 googleId가 있어서 DB 칸을 따로 두지 않고 계산한다
    public SignInMethod getSignInMethod() {
        return googleId != null ? SignInMethod.GOOGLE : SignInMethod.EMAIL;
    }

    // 탈퇴: 2주 안에는 deletedAt을 지우면 복구된다
    public void withdraw(LocalDateTime now) {
        deletedAt = now;
    }

    public boolean isRestorable(LocalDateTime now) {
        return deletedAt != null && now.isBefore(deletedAt.plus(WITHDRAWAL_GRACE_PERIOD));
    }

    public void restore() {
        deletedAt = null;
    }

    // 탈퇴 2주 뒤: 개인정보를 비워 같은 이메일·닉네임을 다시 쓸 수 있게 한다
    public void clearPersonalInfo() {
        email = null;
        nickname = null;
        password = null;
        googleId = null;
    }

    // 한 번도 바꾸지 않았으면(가입 직후) 바로 바꿀 수 있다
    public LocalDateTime getNicknameChangeableAt() {
        return nicknameUpdatedAt == null ? null : nicknameUpdatedAt.plus(NICKNAME_CHANGE_INTERVAL);
    }

    public boolean canChangeNickname(LocalDateTime now) {
        LocalDateTime changeableAt = getNicknameChangeableAt();
        return changeableAt == null || !now.isBefore(changeableAt);
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void changeNickname(String nickname, LocalDateTime now) {
        this.nickname = nickname;
        this.nicknameUpdatedAt = now;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    // 회원·계정 정책: 5번째 실패에 10분, 그 뒤로는 실패할 때마다 30분 잠근다. 성공해야 횟수가 0이 된다
    public void recordLoginFailure(LocalDateTime now) {
        loginFailCount++;
        if (loginFailCount == LOCK_THRESHOLD) {
            lockedUntil = now.plus(FIRST_LOCK_DURATION);
        } else if (loginFailCount > LOCK_THRESHOLD) {
            lockedUntil = now.plus(NEXT_LOCK_DURATION);
        }
    }

    public void resetLoginFailure() {
        loginFailCount = 0;
        lockedUntil = null;
    }

    // 이메일로 가입한 회원. 비밀번호는 암호화한 값을 받는다
    public static Member createByEmail(String email, String encodedPassword, String nickname, String friendCode) {
        return new Member(email, encodedPassword, nickname, null, friendCode);
    }

    // 구글로 처음 로그인해 자동 가입한 회원. 비밀번호가 없다
    public static Member createByGoogle(String googleId, String email, String nickname, String friendCode) {
        return new Member(email, null, nickname, googleId, friendCode);
    }
}
