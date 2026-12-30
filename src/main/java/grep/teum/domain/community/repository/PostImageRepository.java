package grep.teum.domain.community.repository;

import grep.teum.domain.community.entity.PostImage;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostImageRepository extends JpaRepository<PostImage, Long> {

    List<PostImage> findAllByPostIdOrderBySortOrder(Long postId);

    List<PostImage> findAllByPostIdInOrderBySortOrder(Collection<Long> postIds);

    long countByMemberIdAndCreatedAtAfter(Long memberId, LocalDateTime createdAt);

    List<PostImage> findAllByPostIdIsNullAndCreatedAtBefore(LocalDateTime createdAt);

    // 찾은 뒤에 글에 붙었으면 지우지 않고 0을 돌려준다
    @Modifying
    @Query("delete from PostImage i where i.id = :id and i.postId is null")
    int deleteUnattached(Long id);
}
