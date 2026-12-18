package com.readme.domain.techfeed.repository;

import com.readme.domain.techfeed.entity.HnItemTag;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HnItemTagRepository extends JpaRepository<HnItemTag, Long> {

    // 지울 글의 조건은 HnItemRepository.deleteAllByTopRankIsNullAndIdNotIn과 같다.
    // 벌크 DELETE에서는 join을 쓸 수 없어 글 조건은 서브쿼리로 건다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "delete from HnItemTag t where t.hnItem.id in (select h.id from HnItem h where h.topRank is null and h.id not in :keepIds)")
    int deleteAllOfHiddenItems(Collection<Long> keepIds);
}
