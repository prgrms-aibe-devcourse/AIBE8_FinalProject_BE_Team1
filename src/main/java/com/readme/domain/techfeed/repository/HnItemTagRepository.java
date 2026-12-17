package com.readme.domain.techfeed.repository;

import com.readme.domain.techfeed.entity.HnItemTag;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HnItemTagRepository extends JpaRepository<HnItemTag, Long> {

    // [구현] 정리에서 지울 글에 달린 태그를 한 번에 지우는 메서드를 만든다 (#196)
    //  - 지울 글의 조건은 HnItemRepository.deleteAllByTopRankIsNullAndIdNotIn과 같다: 순위가 없고(topRank is null) keepIds 밖
    //  - 태그 테이블에는 topRank가 없다. 태그 → 글을 따라가서 조건을 걸어야 한다 (t.hnItem.id ...)
    //  - 힌트: "where t.hnItem.id in (select ... from HnItem h where ...)" 서브쿼리
    //  - 벌크 DELETE에는 @Modifying이 필요하다. flushAutomatically · clearAutomatically는 HnItemRepository를 본보기로
    //  - 이름 예: deleteAllOfHiddenItems(Collection<Long> keepIds), 반환은 지운 줄 수(int)
}
