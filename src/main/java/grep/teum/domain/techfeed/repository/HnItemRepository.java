package grep.teum.domain.techfeed.repository;

import grep.teum.domain.techfeed.entity.HnItem;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HnItemRepository extends JpaRepository<HnItem, Long> {

    List<HnItem> findAllByHnIdIn(Collection<Long> hnIds);

    List<HnItem> findAllByTopRankIsNotNullOrderByTopRankAsc();

    List<HnItem> findAllByOrderByPostedAtDesc(Limit limit);

    // 태그 두 개가 붙은 글도 한 번만 나오게 join 대신 exists로 거른다
    @Query("""
            select h from HnItem h
            where exists (select 1 from HnItemTag t where t.hnItem = h and t.keywordId in :keywordIds)
            order by h.postedAt desc, h.id desc
            """)
    List<HnItem> findSubscribedItems(Collection<Long> keywordIds, Limit limit);

    // 한 번에 UPDATE하므로 BaseEntity의 @PreUpdate가 돌지 않아 updatedAt을 직접 넣는다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update HnItem h set h.topRank = null, h.updatedAt = :now where h.topRank is not null")
    int updateAllTopRanksToNull(LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from HnItem h where h.topRank is null and h.id not in :keepIds")
    int deleteAllByTopRankIsNullAndIdNotIn(Collection<Long> keepIds);
}
