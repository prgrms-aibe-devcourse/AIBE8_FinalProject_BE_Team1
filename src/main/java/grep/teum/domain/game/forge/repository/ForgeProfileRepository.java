package grep.teum.domain.game.forge.repository;

import grep.teum.domain.game.forge.entity.ForgeProfile;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ForgeProfileRepository extends JpaRepository<ForgeProfile, Long> {

    boolean existsByMemberId(Long memberId);

    // 골드·출석을 바꾸는 요청은 이 메서드로 행을 잠근다. 출석 버튼을 빠르게 두 번 눌러도 한 번만 받는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ForgeProfile p where p.memberId = :memberId")
    Optional<ForgeProfile> findByMemberIdForUpdate(Long memberId);
}
