package grep.teum.domain.community.service;

import grep.teum.domain.community.dto.response.PostLikeResponse;
import grep.teum.domain.community.entity.PostLike;
import grep.teum.domain.community.repository.PostLikeRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.member.service.MemberService;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostLikeService {

    private final PostLikeRepository postLikeRepository;
    private final PostRepository postRepository;
    private final PostService postService;
    private final MemberService memberService;

    // 글을 가장 먼저 잠근다. 다른 조회가 앞서면 기다리는 동안 커밋된 좋아요가 보이지 않아 중복 저장 에러가 난다
    @Transactional
    public PostLikeResponse createLike(Long memberId, Long postId) {
        postRepository.findByIdForUpdate(postId);
        // 탈퇴해도 Access Token은 만료될 때까지 쓸 수 있어서 회원이 있는지 확인한다
        memberService.getMember(memberId);
        postService.getVisiblePost(memberId, postId);

        if (!postLikeRepository.existsByPostIdAndMemberId(postId, memberId)) {
            postLikeRepository.save(new PostLike(postId, memberId));
        }
        return new PostLikeResponse(postLikeRepository.countByPostId(postId), true);
    }

    // createLike와 같은 이유로 글을 가장 먼저 잠근다
    @Transactional
    public PostLikeResponse deleteLike(Long memberId, Long postId) {
        postRepository.findByIdForUpdate(postId);
        postService.getVisiblePost(memberId, postId);

        postLikeRepository.deleteByPostIdAndMemberId(postId, memberId);
        return new PostLikeResponse(postLikeRepository.countByPostId(postId), false);
    }

    // 탈퇴한 지 2주가 지난 회원의 좋아요를 지울 때 쓴다
    @Transactional
    public void deleteLikesByMemberIds(Collection<Long> memberIds) {
        postLikeRepository.deleteAllByMemberIdIn(memberIds);
    }
}
