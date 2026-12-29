package grep.teum.domain.community.repository;

import grep.teum.domain.community.dto.CountPerPost;
import grep.teum.domain.community.entity.Comment;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query("""
            select c from Comment c
            where c.postId = :postId
            and c.id > :afterId
            and c.memberId not in :hiddenMemberIds
            order by c.id""")
    List<Comment> findPage(Long postId, long afterId, Collection<Long> hiddenMemberIds, Limit limit);

    @Query("""
            select new grep.teum.domain.community.dto.CountPerPost(c.postId, count(c)) from Comment c
            where c.postId in :postIds
            and c.memberId not in :hiddenMemberIds
            group by c.postId""")
    List<CountPerPost> countByPostIds(Collection<Long> postIds, Collection<Long> hiddenMemberIds);

    @Modifying
    @Query("delete from Comment c where c.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
