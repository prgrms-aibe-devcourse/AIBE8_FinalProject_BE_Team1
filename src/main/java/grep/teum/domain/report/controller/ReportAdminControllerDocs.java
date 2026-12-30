package grep.teum.domain.report.controller;

import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.report.dto.request.ReportHandleRequest;
import grep.teum.domain.report.dto.response.ReportResponse;
import grep.teum.global.response.CursorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface ReportAdminControllerDocs {

    @Operation(
            summary = "처리하지 않은 신고 목록",
            description = "먼저 신고된 것부터 20개씩 준다. 같은 글·댓글의 신고는 하나로 묶는다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION")
    ResponseEntity<CursorResponse<ReportResponse>> getPendingReports(
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") Long cursor);

    @Operation(
            summary = "신고된 1:1 메시지의 앞뒤 대화",
            description = "신고된 메시지와 앞뒤 10개씩만 오래된 것부터 준다. 신고된 메시지는 id가 신고 목록의 targetId와 같은 것이다. "
                    + "ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION, 없거나 1:1 메시지가 아닌 신고는 404 REPORT_NOT_FOUND_EXCEPTION, "
                    + "이미 처리했으면 409 REPORT_ALREADY_HANDLED_EXCEPTION")
    ResponseEntity<List<ChatRoomMessageResponse>> getReportedMessages(Long reportId);

    @Operation(
            summary = "신고 승인·기각",
            description =
                    "같은 글·댓글의 처리하지 않은 신고를 함께 처리한다. 승인하면 가리고 작성자에게 경고 → 3일 → 7일 순서로 제재를 준다. 기각하면 다시 보인다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION, 없는 신고는 404 REPORT_NOT_FOUND_EXCEPTION, 이미 처리했으면 409 REPORT_ALREADY_HANDLED_EXCEPTION")
    ResponseEntity<Void> handleReport(Long reportId, ReportHandleRequest request);
}
