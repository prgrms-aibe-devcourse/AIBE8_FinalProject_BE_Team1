package com.readme.domain.keyword.repository;

import com.readme.domain.keyword.entity.Subscription;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    boolean existsByMemberIdAndKeywordId(Long memberId, Long keywordId);

    @Modifying
    @Query("delete from Subscription s where s.memberId = :memberId and s.keyword.id = :keywordId")
    int deleteByMemberIdAndKeywordId(Long memberId, Long keywordId);

    @EntityGraph(attributePaths = "keyword")
    List<Subscription> findAllByMemberIdOrderByIdAsc(Long memberId);
}
