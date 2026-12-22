package grep.teum.domain.member.repository;

import grep.teum.domain.member.entity.Member;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);

    boolean existsByEmail(String email);

    // 탈퇴한 지 2주가 지났는데 아직 개인정보가 남은 회원
    List<Member> findAllByDeletedAtBeforeAndEmailIsNotNull(LocalDateTime deletedBefore);

    boolean existsByNickname(String nickname);

    @Query("select m.id from Member m where m.deletedAt is not null")
    List<Long> findAllIdsByDeletedAtIsNotNull();

    // like의 %·_는 Spring Data가 이스케이프해서 글자 그대로 찾는다
    List<Member> findAllByNicknameContainingAndDeletedAtIsNull(String keyword);

    boolean existsByFriendCode(String friendCode);

    Optional<Member> findByGoogleId(String googleId);
}
