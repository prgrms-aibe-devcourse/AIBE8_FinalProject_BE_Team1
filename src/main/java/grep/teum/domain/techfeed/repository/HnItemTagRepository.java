package grep.teum.domain.techfeed.repository;

import grep.teum.domain.techfeed.entity.HnItemTag;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HnItemTagRepository extends JpaRepository<HnItemTag, Long> {

    // (keyword_id, hn_item_id)가 유니크라 태그 수가 곧 그 키워드가 붙은 글 수다
    long countByKeywordId(Long keywordId);

    // 지울 글의 조건은 HnItemRepository.deleteAllByTopRankIsNullAndIdNotIn과 같다.
    // 벌크 DELETE에서는 join을 쓸 수 없어 글 조건은 서브쿼리로 건다
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "delete from HnItemTag t where t.hnItem.id in (select h.id from HnItem h where h.topRank is null and h.id not in :keepIds)")
    int deleteAllOfHiddenItems(Collection<Long> keepIds);
}
