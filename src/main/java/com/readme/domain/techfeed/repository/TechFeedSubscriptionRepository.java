package com.readme.domain.techfeed.repository;

import com.readme.domain.techfeed.entity.TechFeedSubscription;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TechFeedSubscriptionRepository extends JpaRepository<TechFeedSubscription, Long> {

    boolean existsByMemberIdAndKeywordId(Long memberId, Long keywordId);

    long countByMemberId(Long memberId);

    List<TechFeedSubscription> findAllByMemberIdOrderByIdAsc(Long memberId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TechFeedSubscription s where s.memberId = :memberId and s.keywordId = :keywordId")
    int deleteByMemberIdAndKeywordId(Long memberId, Long keywordId);
}
