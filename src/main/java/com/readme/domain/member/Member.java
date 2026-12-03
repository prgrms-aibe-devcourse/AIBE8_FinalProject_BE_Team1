package com.readme.domain.member;

import com.readme.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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

    private Member(String email, String password, String nickname, String friendCode) {
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.friendCode = friendCode;
        this.role = MemberRole.USER;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    // 이메일로 가입한 회원. 비밀번호는 암호화한 값을 받는다
    public static Member createByEmail(String email, String encodedPassword, String nickname, String friendCode) {
        return new Member(email, encodedPassword, nickname, friendCode);
    }
}
