package grep.teum.domain.community.service;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.community.dto.CountPerPost;
import grep.teum.domain.community.dto.request.PostRequest;
import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.community.dto.response.PostResponse;
import grep.teum.domain.community.dto.response.PostSummaryResponse;
import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.mapper.PostMapper;
import grep.teum.domain.community.repository.CommentRepository;
import grep.teum.domain.community.repository.PostLikeRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.community.validation.ProfanityChecker;
import grep.teum.domain.member.service.MemberService;
import grep.teum.domain.report.service.SanctionService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostService {

    private static final int PAGE_SIZE = 20;

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final PostMapper postMapper;
    private final AuthorService authorService;
    private final PostImageService postImageService;
    private final MemberService memberService;
    private final MemberBlockService memberBlockService;
    private final ProfanityChecker profanityChecker;
    private final SanctionService sanctionService;

    // 로그인하지 않았으면 viewerId가 null이다
    public CursorResponse<PostSummaryResponse> getPosts(Long viewerId, String keyword, Long cursor) {
        long beforeId = cursor == null ? Long.MAX_VALUE : cursor;
        List<Long> hiddenMemberIds = authorService.getHiddenMemberIds(viewerId);
        // 다음 페이지가 있는지 알려고 한 개 더 가져온다
        List<Post> found = postRepository.findPage(beforeId, keyword.strip(), hiddenMemberIds, Limit.of(PAGE_SIZE + 1));
        if (found.isEmpty()) return CursorResponse.empty();

        List<Post> posts = found.stream().limit(PAGE_SIZE).toList();
        String nextCursor = String.valueOf(posts.getLast().getId());
        return CursorResponse.of(toSummaryResponses(posts, hiddenMemberIds), nextCursor, found.size() > PAGE_SIZE);
    }

    // 공지는 하나뿐이고, 없으면 빈 목록이다. 이용 규칙이라 차단한 사이여도 보여 준다
    public List<PostSummaryResponse> getNotices(Long viewerId) {
        List<Post> notices = postRepository.findNotices();
        if (notices.isEmpty()) return List.of();
        return toSummaryResponses(notices, authorService.getHiddenMemberIds(viewerId));
    }

    private List<PostSummaryResponse> toSummaryResponses(List<Post> posts, List<Long> hiddenMemberIds) {
        Map<Long, AuthorResponse> authors =
                authorService.getAuthors(posts.stream().map(Post::getMemberId).toList());
        Map<Long, Long> commentCounts = countComments(posts, hiddenMemberIds);
        Map<Long, Long> likeCounts = countLikes(posts);
        return posts.stream()
                .map(post -> postMapper.toSummaryResponse(
                        post,
                        authors.get(post.getMemberId()),
                        commentCounts.getOrDefault(post.getId(), 0L),
                        likeCounts.getOrDefault(post.getId(), 0L)))
                .toList();
    }

    // 차단한 사이인 회원의 댓글은 목록에 안 보이므로 수에서도 뺀다
    private Map<Long, Long> countComments(List<Post> posts, List<Long> hiddenMemberIds) {
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        return commentRepository.countByPostIds(postIds, hiddenMemberIds).stream()
                .collect(Collectors.toMap(CountPerPost::postId, CountPerPost::count));
    }

    private Map<Long, Long> countLikes(List<Post> posts) {
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        return postLikeRepository.countByPostIds(postIds).stream()
                .collect(Collectors.toMap(CountPerPost::postId, CountPerPost::count));
    }

    // 조회수를 먼저 올려야 올린 값이 응답에 나온다. 차단한 사이라 예외가 나면 올린 조회수도 되돌아간다
    @Transactional
    public PostResponse viewPost(Long viewerId, Long postId) {
        if (postRepository.increaseViewCount(postId) == 0) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND_EXCEPTION);
        }
        return toResponse(getVisiblePost(viewerId, postId), viewerId);
    }

    // 차단한 사이라고 알려 주면 차단당한 사실이 드러나서 없는 글로 답한다. 공지는 차단한 사이여도 보여 준다
    // 신고로 가린 글은 작성자에게도 없는 글로 답한다
    public Post getVisiblePost(Long viewerId, Long postId) {
        Post post = getPost(postId);
        boolean isBlocked = !post.isNotice()
                && viewerId != null
                && memberBlockService.existsBlockBetween(viewerId, post.getMemberId());
        if (post.isHidden() || isBlocked) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND_EXCEPTION);
        }
        return post;
    }

    @Transactional
    public PostResponse createPost(Long memberId, PostRequest request) {
        // 탈퇴해도 Access Token은 만료될 때까지 쓸 수 있어서 회원이 있는지 확인한다
        memberService.getMember(memberId);
        sanctionService.validateNotSuspended(memberId);
        validateNoProfanity(request);
        Post post = postRepository.save(
                new Post(memberId, request.getTitle(), request.getContent(), request.getSourceUrl()));
        postImageService.attachImages(memberId, post.getId(), request.getImageIds());
        return toResponse(post, memberId);
    }

    @Transactional
    public PostResponse updatePost(Long memberId, Long postId, PostRequest request) {
        Post post = getMyPost(memberId, postId);
        if (post.isHidden()) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND_EXCEPTION);
        }
        sanctionService.validateNotSuspended(memberId);
        validateNoProfanity(request);
        post.update(request.getTitle(), request.getContent(), request.getSourceUrl());
        postImageService.attachImages(memberId, postId, request.getImageIds());
        // 저장해야 updatedAt이 바뀐다. 응답을 만들기 전에 저장해서 새 수정 시각을 준다
        postRepository.flush();
        return toResponse(post, memberId);
    }

    @Transactional
    public void deletePost(Long memberId, Long postId) {
        postRepository.delete(getMyPost(memberId, postId));
    }

    // 관리자가 규칙을 어긴 글을 지울 때 쓴다. 관리자인지는 SecurityConfig가 주소로 확인한다
    @Transactional
    public void deletePostByAdmin(Long postId) {
        postRepository.delete(getPost(postId));
    }

    @Transactional
    public void changeNotice(Long postId) {
        getPost(postId);
        postRepository.changeNotice(postId);
    }

    @Transactional
    public void removeNotice(Long postId) {
        getPost(postId);
        postRepository.removeNotice(postId);
    }

    // 신고할 글을 잠그고 가져온다. 잠금이 첫 조회여야 하므로 트랜잭션에서 가장 먼저 부른다
    @Transactional
    public Post getReportablePost(Long memberId, Long postId) {
        postRepository.findByIdForUpdate(postId);
        Post post = getVisiblePost(memberId, postId);
        if (post.isNotice() || post.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.REPORT_NOT_ALLOWED_EXCEPTION);
        }
        return post;
    }

    // 신고가 쌓이거나 관리자가 처리할 때 쓴다. 이미 지운 글이면 아무 일도 하지 않는다
    @Transactional
    public void changeHidden(Long postId, boolean hidden) {
        postRepository.changeHidden(postId, hidden);
    }

    // 탈퇴한 지 2주가 지난 회원의 글을 지울 때 쓴다
    @Transactional
    public void deletePostsByMemberIds(Collection<Long> memberIds) {
        postRepository.deleteAllByMemberIdIn(memberIds);
    }

    private Post getMyPost(Long memberId, Long postId) {
        Post post = getPost(postId);
        if (!post.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN_EXCEPTION);
        }
        return post;
    }

    private Post getPost(Long postId) {
        return postRepository
                .findById(postId)
                .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND_EXCEPTION));
    }

    private void validateNoProfanity(PostRequest request) {
        if (profanityChecker.containsProfanity(request.getTitle())
                || profanityChecker.containsProfanity(request.getContent())) {
            throw new BusinessException(ErrorCode.PROFANITY_EXCEPTION);
        }
    }

    private PostResponse toResponse(Post post, Long viewerId) {
        AuthorResponse author =
                authorService.getAuthors(List.of(post.getMemberId())).get(post.getMemberId());
        long commentCount = countComments(List.of(post), authorService.getHiddenMemberIds(viewerId))
                .getOrDefault(post.getId(), 0L);
        long likeCount = postLikeRepository.countByPostId(post.getId());
        boolean isLiked = viewerId != null && postLikeRepository.existsByPostIdAndMemberId(post.getId(), viewerId);
        return postMapper.toResponse(
                post,
                author,
                commentCount,
                likeCount,
                isLiked,
                post.isWrittenBy(viewerId),
                postImageService.getImages(post.getId()));
    }
}
