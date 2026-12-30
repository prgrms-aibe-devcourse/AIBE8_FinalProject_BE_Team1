package grep.teum.domain.member.repository;

import grep.teum.domain.member.entity.Member;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);

    // 비밀번호를 확인하는 요청은 아래 두 메서드로 행을 잠근다. 틀린 비밀번호가 동시에 와도 실패 횟수를 빠짐없이 센다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.email = :email")
    Optional<Member> findByEmailForUpdate(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :memberId")
    Optional<Member> findByIdForUpdate(Long memberId);

    boolean existsByEmail(String email);

    // 탈퇴한 지 2주가 지났는데 아직 개인정보가 남은 회원
    List<Member> findAllByDeletedAtBeforeAndEmailIsNotNull(LocalDateTime deletedBefore);

    boolean existsByIdAndEmailIsNull(Long memberId);

    boolean existsByNickname(String nickname);

    @Query("select m.id from Member m where m.deletedAt is not null")
    List<Long> findAllIdsByDeletedAtIsNotNull();

    // like의 %·_는 Spring Data가 이스케이프해서 글자 그대로 찾는다
    List<Member> findAllByNicknameContainingAndDeletedAtIsNull(String keyword);

    boolean existsByFriendCode(String friendCode);

    Optional<Member> findByFriendCode(String friendCode);

    Optional<Member> findByGoogleId(String googleId);
}
