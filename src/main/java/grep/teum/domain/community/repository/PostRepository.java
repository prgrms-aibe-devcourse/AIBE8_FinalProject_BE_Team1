package grep.teum.domain.community.repository;

import grep.teum.domain.community.entity.Post;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
            and p.hidden = false
            order by p.id desc""")
    List<Post> findPage(Long beforeId, String keyword, Collection<Long> hiddenMemberIds, Limit limit);

    // 글이 있으면 1, 없으면 0. DB에서 바로 더해서 동시에 조회해도 빠지지 않는다
    @Modifying
    @Query("update Post p set p.viewCount = p.viewCount + 1 where p.id = :postId")
    int increaseViewCount(Long postId);

    @Query("select p from Post p where p.notice = true and p.hidden = false")
    List<Post> findNotices();

    // 이 글만 공지로 남긴다. 한 문장으로 바꿔서 관리자 둘이 동시에 고정해도 공지가 둘이 되지 않는다
    @Modifying
    @Query(
            "update Post p set p.notice = case when p.id = :postId then true else false end where p.notice = true or p.id = :postId")
    void changeNotice(Long postId);

    @Modifying
    @Query("update Post p set p.notice = false where p.id = :postId")
    void removeNotice(Long postId);

    @Modifying
    @Query("update Post p set p.hidden = :hidden where p.id = :postId")
    void changeHidden(Long postId, boolean hidden);

    // 같은 글의 좋아요나 신고 요청을 한 번에 하나씩 처리하려고 잠근다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Post p where p.id = :postId")
    Optional<Post> findByIdForUpdate(Long postId);

    @Modifying
    @Query("delete from Post p where p.memberId in :memberIds")
    void deleteAllByMemberIdIn(Collection<Long> memberIds);
}
