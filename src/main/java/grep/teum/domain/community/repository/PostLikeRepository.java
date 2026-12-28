package grep.teum.domain.community.repository;

import grep.teum.domain.community.dto.CountPerPost;
import grep.teum.domain.community.entity.PostLike;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {

    boolean existsByPostIdAndMemberId(Long postId, Long memberId);

    long countByPostId(Long postId);

    @Query("""
            select new grep.teum.domain.community.dto.CountPerPost(l.postId, count(l)) from PostLike l
            where l.postId in :postIds
            group by l.postId""")
    List<CountPerPost> countByPostIds(Collection<Long> postIds);

    @Modifying
    @Query("delete from PostLike l where l.postId = :postId and l.memberId = :memberId")
    void deleteByPostIdAndMemberId(Long postId, Long memberId);

    @Modifying
    @Query("delete from PostLike l where l.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
