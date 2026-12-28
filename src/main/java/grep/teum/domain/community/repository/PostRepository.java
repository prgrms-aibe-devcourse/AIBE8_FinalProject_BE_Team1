package grep.teum.domain.community.repository;

import grep.teum.domain.community.entity.Post;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostRepository extends JpaRepository<Post, Long> {

    // keyword가 빈 문자열이면 locate가 1이라 모든 글이 나온다. like와 달리 %·_도 글자 그대로 찾는다
    // shortcut: 글을 하나씩 훑어 찾는다. 글이 수만 개가 되어 검색이 느려지면 FULLTEXT 인덱스로 바꾼다
    @Query("""
            select p from Post p
            where p.id < :beforeId
            and (locate(:keyword, p.title) > 0 or locate(:keyword, p.content) > 0)
            and p.memberId not in :hiddenMemberIds
            order by p.id desc""")
    List<Post> findPage(Long beforeId, String keyword, Collection<Long> hiddenMemberIds, Limit limit);

    // 글이 있으면 1, 없으면 0. DB에서 바로 더해서 동시에 조회해도 빠지지 않는다
    @Modifying
    @Query("update Post p set p.viewCount = p.viewCount + 1 where p.id = :postId")
    int increaseViewCount(Long postId);

    @Modifying
    @Query("delete from Post p where p.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
