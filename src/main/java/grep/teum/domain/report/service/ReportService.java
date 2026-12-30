package grep.teum.domain.report.service;

import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.service.ChatMessageService;
import grep.teum.domain.chat.service.ChatRoomService;
import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.community.dto.response.PostImageResponse;
import grep.teum.domain.community.service.AuthorService;
import grep.teum.domain.community.service.CommentService;
import grep.teum.domain.community.service.PostImageService;
import grep.teum.domain.community.service.PostService;
import grep.teum.domain.member.service.MemberService;
import grep.teum.domain.report.dto.request.ReportRequest;
import grep.teum.domain.report.dto.response.ReportResponse;
import grep.teum.domain.report.entity.Report;
import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.enums.ReportStatus;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.domain.report.enums.SanctionType;
import grep.teum.domain.report.mapper.ReportMapper;
import grep.teum.domain.report.repository.ReportRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final int PAGE_SIZE = 20;

    private final ReportRepository reportRepository;
    private final ReportMapper reportMapper;
    private final SanctionService sanctionService;
    private final PostService postService;
    private final CommentService commentService;
    private final PostImageService postImageService;
    private final AuthorService authorService;
    private final MemberService memberService;
    private final ChatMessageService chatMessageService;
    private final ChatRoomService chatRoomService;

    // 대상을 가장 먼저 잠근다. 다른 조회가 앞서면 기다리는 동안 커밋된 신고가 보이지 않아, 세 명이 신고해도 가려지지 않을 수 있다
    // READ_COMMITTED: 1:1 메시지는 대화방 번호를 먼저 찾아야 해서 잠금이 첫 조회가 아니다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void createReport(Long memberId, ReportRequest request) {
        Report report = toReport(memberId, request);
        // 탈퇴해도 Access Token은 만료될 때까지 쓸 수 있어서 회원이 있는지 확인한다
        memberService.getMember(memberId);
        if (reportRepository.existsByReporterIdAndTargetTypeAndTargetId(
                memberId, report.getTargetType(), report.getTargetId())) {
            throw new BusinessException(ErrorCode.ALREADY_REPORTED_EXCEPTION);
        }

        reportRepository.save(report);
        long count = reportRepository.countByTargetTypeAndTargetIdAndStatus(
                report.getTargetType(), report.getTargetId(), ReportStatus.PENDING);
        if (count >= report.getTargetType().getHideCount()) {
            changeHidden(report, true);
        }
    }

    private Report toReport(Long memberId, ReportRequest request) {
        return switch (request.getTargetType()) {
            case POST ->
                Report.ofPost(
                        memberId, postService.getReportablePost(memberId, request.getTargetId()), request.getReason());
            case COMMENT ->
                Report.ofComment(
                        memberId,
                        commentService.getReportableComment(memberId, request.getTargetId()),
                        request.getReason());
            case CHAT_MESSAGE ->
                Report.ofChatMessage(
                        memberId,
                        chatMessageService.getReportableMessage(memberId, request.getTargetId()),
                        request.getReason());
            case CHAT_ROOM_MESSAGE ->
                Report.ofChatRoomMessage(
                        memberId,
                        chatRoomService.getReportableMessage(memberId, request.getTargetId()),
                        request.getReason());
        };
    }

    public CursorResponse<ReportResponse> getPendingReports(Long cursor) {
        long afterId = cursor == null ? 0 : cursor;
        // 다음 페이지가 있는지 알려고 한 개 더 가져온다
        List<Report> found = reportRepository.findFirstPendingPerTarget(afterId, Limit.of(PAGE_SIZE + 1));
        if (found.isEmpty()) return CursorResponse.empty();

        List<Report> reports = found.stream().limit(PAGE_SIZE).toList();
        String nextCursor = String.valueOf(reports.getLast().getId());
        return CursorResponse.of(toResponses(reports), nextCursor, found.size() > PAGE_SIZE);
    }

    private List<ReportResponse> toResponses(List<Report> reports) {
        List<Long> targetIds = reports.stream().map(Report::getTargetId).toList();
        List<Long> memberIds = reports.stream().map(Report::getReportedMemberId).toList();
        List<Long> postIds = reports.stream()
                .filter(report -> report.getTargetType() == ReportTargetType.POST)
                .map(Report::getTargetId)
                .toList();
        // 글 번호와 댓글 번호가 같을 수 있어서, 아래에서 종류까지 같은 것만 고른다
        List<Report> pendingReports = reportRepository.findAllByStatusAndTargetIdIn(ReportStatus.PENDING, targetIds);
        Map<Long, AuthorResponse> authors = authorService.getAuthors(memberIds);
        Map<Long, SanctionType> nextSanctions = sanctionService.getNextTypes(memberIds);
        Map<Long, List<PostImageResponse>> images = postImageService.getImagesByPostIds(postIds);

        return reports.stream()
                .map(report -> {
                    List<ReportReason> reasons = pendingReports.stream()
                            .filter(report::isSameTarget)
                            .map(Report::getReason)
                            .toList();
                    return reportMapper.toResponse(
                            report,
                            authors.get(report.getReportedMemberId()),
                            report.getTargetType() == ReportTargetType.POST
                                    ? images.getOrDefault(report.getTargetId(), List.of())
                                    : List.of(),
                            reasons.stream().distinct().toList(),
                            reasons.size(),
                            report.getTargetType() == ReportTargetType.CHAT_MESSAGE
                                            || report.getTargetType() == ReportTargetType.CHAT_ROOM_MESSAGE
                                    ? null
                                    : nextSanctions.get(report.getReportedMemberId()));
                })
                .toList();
    }

    // 검토가 끝난 뒤에도 개인 대화를 계속 볼 수 없게 처리하지 않은 신고만 보여 준다
    public List<ChatRoomMessageResponse> getReportedMessages(Long reportId) {
        Report report = reportRepository
                .findById(reportId)
                .filter(found -> found.getTargetType() == ReportTargetType.CHAT_ROOM_MESSAGE)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND_EXCEPTION));
        if (report.getStatus() != ReportStatus.PENDING) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_HANDLED_EXCEPTION);
        }
        return chatRoomService.getMessagesAround(report.getTargetId());
    }

    // 신고 하나를 처리하면 같은 대상의 처리하지 않은 신고도 함께 처리된다. 관리자인지는 SecurityConfig가 주소로 확인한다
    // createReport와 같은 순서로 대상을 먼저 잠가야, 처리하는 사이에 들어온 신고가 남지 않는다
    // READ_COMMITTED: 같은 대화방의 다른 신고를 방금 처리했으면 그 결과가 보여야 대화방을 지울지 정할 수 있다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void handleReport(Long reportId, boolean accepted) {
        Report report = reportRepository
                .findById(reportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.REPORT_NOT_FOUND_EXCEPTION));
        changeHidden(report, accepted);

        ReportStatus status = accepted ? ReportStatus.ACCEPTED : ReportStatus.REJECTED;
        int handledCount = reportRepository.handlePending(
                report.getTargetType(), report.getTargetId(), status, LocalDateTime.now());
        if (handledCount == 0) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_HANDLED_EXCEPTION);
        }
        if (report.getTargetType() == ReportTargetType.CHAT_MESSAGE) {
            // 채팅 제재는 게시판과 단계가 달라서 여기서 주지 않는다 (#436)
            chatMessageService.deleteIfExpired(report.getTargetId());
        } else if (report.getTargetType() == ReportTargetType.CHAT_ROOM_MESSAGE) {
            chatRoomService.deleteAfterReview(report.getTargetId());
            // 검토하는 사이에 탈퇴 유예가 끝난 회원이면 남겨 둔 신고도 지운다
            if (memberService.isCleared(report.getReportedMemberId())) {
                deleteReportsByReportedMemberIds(List.of(report.getReportedMemberId()));
            }
        } else if (accepted) {
            sanctionService.createSanction(report.getReportedMemberId(), reportId);
        }
    }

    // 이미 지운 글이나 댓글이나 메시지면 아무 일도 하지 않는다
    private void changeHidden(Report report, boolean hidden) {
        switch (report.getTargetType()) {
            case POST -> postService.changeHidden(report.getTargetId(), hidden);
            case COMMENT -> commentService.changeHidden(report.getTargetId(), hidden);
            case CHAT_MESSAGE -> chatMessageService.changeHidden(report.getTargetId(), hidden);
            case CHAT_ROOM_MESSAGE -> chatRoomService.changeHidden(report.getTargetId(), hidden);
        }
    }

    // 탈퇴한 지 2주가 지난 회원이 쓴 글의 사본을 지울 때 쓴다. 검토 중인 1:1 채팅 신고는 남긴다
    @Transactional
    public void deleteReportsByReportedMemberIds(Collection<Long> memberIds) {
        reportRepository.deleteAllByReportedMemberIdIn(memberIds);
    }
}
