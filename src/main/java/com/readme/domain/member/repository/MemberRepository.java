package com.readme.domain.member.repository;

import com.readme.domain.member.entity.Member;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);

    boolean existsByEmail(String email);

    // 탈퇴한 지 2주가 지났는데 아직 개인정보가 남은 회원
    List<Member> findAllByDeletedAtBeforeAndEmailIsNotNull(LocalDateTime deletedBefore);

    boolean existsByNickname(String nickname);

    boolean existsByFriendCode(String friendCode);

    Optional<Member> findByGoogleId(String googleId);
}
