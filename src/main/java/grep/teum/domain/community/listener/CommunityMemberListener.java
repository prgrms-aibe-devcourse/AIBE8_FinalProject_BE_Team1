package grep.teum.domain.community.listener;

import grep.teum.domain.community.service.CommentService;
import grep.teum.domain.community.service.PostLikeService;
import grep.teum.domain.community.service.PostService;
import grep.teum.domain.member.dto.MembersClearedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 탈퇴한 지 2주가 지난 회원의 글과 댓글, 좋아요를 지운다. 회원 정리와 같은 트랜잭션에서 돌아서, 여기서 실패하면 회원 정리도 취소되고 다음 날 다시 한다.
 */
@Component
@RequiredArgsConstructor
public class CommunityMemberListener {

    private final PostService postService;
    private final CommentService commentService;
    private final PostLikeService postLikeService;

    @EventListener
    public void handle(MembersClearedEvent event) {
        postService.deletePostsByMemberIds(event.memberIds());
        commentService.deleteCommentsByMemberIds(event.memberIds());
        postLikeService.deleteLikesByMemberIds(event.memberIds());
    }
}
