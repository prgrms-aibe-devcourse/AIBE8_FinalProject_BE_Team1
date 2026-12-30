package grep.teum.domain.friend.repository;

import grep.teum.domain.friend.entity.Friend;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

// 두 회원 id는 어느 순서로 넘겨도 된다. 작은 id를 앞 칸에 맞추는 일은 쿼리가 한다
public interface FriendRepository extends JpaRepository<Friend, Long> {

    // 새로 저장하면 1, 이미 친구면 0. 둘이 동시에 서로를 추가해도 unique 키 에러 없이 한 줄만 남는다
    @Modifying
    @Query(value = """
            insert ignore into friend (low_member_id, high_member_id, created_at, updated_at)
            values (least(:memberId, :otherMemberId), greatest(:memberId, :otherMemberId), :now, :now)""", nativeQuery = true)
    int createIfAbsent(Long memberId, Long otherMemberId, LocalDateTime now);

    @Modifying
    @Query("""
            delete from Friend f
            where f.lowMemberId = least(:memberId, :otherMemberId)
            and f.highMemberId = greatest(:memberId, :otherMemberId)""")
    void deleteBetween(Long memberId, Long otherMemberId);

    @Query("""
            select count(f) > 0 from Friend f
            where f.lowMemberId = least(:memberId, :otherMemberId)
            and f.highMemberId = greatest(:memberId, :otherMemberId)""")
    boolean existsBetween(Long memberId, Long otherMemberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select f from Friend f
            where f.lowMemberId = least(:memberId, :otherMemberId)
            and f.highMemberId = greatest(:memberId, :otherMemberId)""")
    Optional<Friend> findBetweenForUpdate(Long memberId, Long otherMemberId);

    @Query("""
            select f.id from Friend f
            where f.lowMemberId = least(:memberId, :otherMemberId)
            and f.highMemberId = greatest(:memberId, :otherMemberId)""")
    Optional<Long> findIdBetween(Long memberId, Long otherMemberId);

    @Query("select f from Friend f where f.lowMemberId = :memberId or f.highMemberId = :memberId order by f.id desc")
    List<Friend> findAllByMemberId(Long memberId);
}
