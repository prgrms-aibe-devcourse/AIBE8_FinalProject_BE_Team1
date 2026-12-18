package com.readme.domain.keyword.repository;

import com.readme.domain.keyword.entity.SubscriptionCount;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionCountRepository extends JpaRepository<SubscriptionCount, Long> {

    @Modifying
    @Query(value = """
            insert into subscription_count (member_id, subscribed_count, created_at, updated_at)
            values (:memberId, 0, :now, :now)
            on duplicate key update member_id = member_id""", nativeQuery = true)
    void createIfAbsent(Long memberId, LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sc FROM SubscriptionCount sc WHERE sc.memberId = :memberId")
    Optional<SubscriptionCount> findByMemberIdForUpdate(Long memberId);

    @Modifying
    @Query("""
            update SubscriptionCount c
            set c.subscribedCount = c.subscribedCount - 1, c.updatedAt = :now
            where c.memberId = :memberId and c.subscribedCount > 0""")
    int decrease(Long memberId, LocalDateTime now);
}
