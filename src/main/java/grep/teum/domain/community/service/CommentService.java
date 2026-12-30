package grep.teum.domain.community.service;

import grep.teum.domain.community.dto.request.CommentRequest;
import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.community.dto.response.CommentResponse;
import grep.teum.domain.community.entity.Comment;
import grep.teum.domain.community.mapper.CommentMapper;
import grep.teum.domain.community.repository.CommentRepository;
import grep.teum.domain.community.validation.ProfanityChecker;
import grep.teum.domain.member.service.MemberService;
import grep.teum.domain.report.service.SanctionService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private static final int PAGE_SIZE = 20;

    private final CommentRepository commentRepository;
    private final CommentMapper commentMapper;
    private final PostService postService;
    private final AuthorService authorService;
    private final MemberService memberService;
    private final ProfanityChecker profanityChecker;
    private final SanctionService sanctionService;

    // 로그인하지 않았으면 viewerId가 null이다
    public CursorResponse<CommentResponse> getComments(Long viewerId, Long postId, Long cursor) {
        postService.getVisiblePost(viewerId, postId);
        long afterId = cursor == null ? 0 : cursor;
        // 다음 페이지가 있는지 알려고 한 개 더 가져온다
        List<Comment> found = commentRepository.findPage(
                postId, afterId, authorService.getHiddenMemberIds(viewerId), Limit.of(PAGE_SIZE + 1));
        if (found.isEmpty()) return CursorResponse.empty();

        List<Comment> comments = found.stream().limit(PAGE_SIZE).toList();
        String nextCursor = String.valueOf(comments.getLast().getId());
        return CursorResponse.of(toResponses(comments, viewerId), nextCursor, found.size() > PAGE_SIZE);
    }

    @Transactional
    public CommentResponse createComment(Long memberId, Long postId, CommentRequest request) {
        // 탈퇴해도 Access Token은 만료될 때까지 쓸 수 있어서 회원이 있는지 확인한다
        memberService.getMember(memberId);
        sanctionService.validateNotSuspended(memberId);
        postService.getVisiblePost(memberId, postId);
        validateNoProfanity(request);

        Comment comment = commentRepository.save(new Comment(postId, memberId, request.getContent()));
        return toResponse(comment, memberId);
    }

    @Transactional
    public CommentResponse updateComment(Long memberId, Long commentId, CommentRequest request) {
        Comment comment = getMyComment(memberId, commentId);
        if (comment.isHidden()) {
            throw new BusinessException(ErrorCode.COMMENT_NOT_FOUND_EXCEPTION);
        }
        sanctionService.validateNotSuspended(memberId);
        validateNoProfanity(request);

        comment.update(request.getContent());
        // 저장해야 updatedAt이 바뀐다. 응답을 만들기 전에 저장해서 새 수정 시각을 준다
        commentRepository.flush();
        return toResponse(comment, memberId);
    }

    @Transactional
    public void deleteComment(Long memberId, Long commentId) {
        commentRepository.delete(getMyComment(memberId, commentId));
    }

    // 관리자가 규칙을 어긴 댓글을 지울 때 쓴다. 관리자인지는 SecurityConfig가 주소로 확인한다
    @Transactional
    public void deleteCommentByAdmin(Long commentId) {
        commentRepository.delete(getComment(commentId));
    }

    // 신고할 댓글을 잠그고 가져온다. 잠금이 첫 조회여야 하므로 트랜잭션에서 가장 먼저 부른다
    @Transactional
    public Comment getReportableComment(Long memberId, Long commentId) {
        Comment comment = commentRepository
                .findByIdForUpdate(commentId)
                .filter(found -> !found.isHidden()
                        && !authorService.getHiddenMemberIds(memberId).contains(found.getMemberId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND_EXCEPTION));
        postService.getVisiblePost(memberId, comment.getPostId());
        if (comment.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.REPORT_NOT_ALLOWED_EXCEPTION);
        }
        return comment;
    }

    // 신고가 쌓이거나 관리자가 처리할 때 쓴다. 이미 지운 댓글이면 아무 일도 하지 않는다
    @Transactional
    public void changeHidden(Long commentId, boolean hidden) {
        commentRepository.changeHidden(commentId, hidden);
    }

    // 탈퇴한 지 2주가 지난 회원의 댓글을 지울 때 쓴다
    @Transactional
    public void deleteCommentsByMemberIds(Collection<Long> memberIds) {
        commentRepository.deleteAllByMemberIdIn(memberIds);
    }

    private Comment getMyComment(Long memberId, Long commentId) {
        Comment comment = getComment(commentId);
        if (!comment.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN_EXCEPTION);
        }
        return comment;
    }

    private Comment getComment(Long commentId) {
        return commentRepository
                .findById(commentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND_EXCEPTION));
    }

    private void validateNoProfanity(CommentRequest request) {
        if (profanityChecker.containsProfanity(request.getContent())) {
            throw new BusinessException(ErrorCode.PROFANITY_EXCEPTION);
        }
    }

    private CommentResponse toResponse(Comment comment, Long viewerId) {
        return toResponses(List.of(comment), viewerId).getFirst();
    }

    private List<CommentResponse> toResponses(List<Comment> comments, Long viewerId) {
        Map<Long, AuthorResponse> authors = authorService.getAuthors(
                comments.stream().map(Comment::getMemberId).toList());
        return comments.stream()
                .map(comment -> commentMapper.toResponse(
                        comment, authors.get(comment.getMemberId()), comment.isWrittenBy(viewerId)))
                .toList();
    }
}
