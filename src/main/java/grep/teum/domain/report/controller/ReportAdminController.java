package grep.teum.domain.report.controller;

import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.report.dto.request.ReportHandleRequest;
import grep.teum.domain.report.dto.response.ReportResponse;
import grep.teum.domain.report.service.ReportService;
import grep.teum.global.response.CursorResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/reports")
public class ReportAdminController implements ReportAdminControllerDocs {

    private final ReportService reportService;

    @Override
    @GetMapping
    public ResponseEntity<CursorResponse<ReportResponse>> getPendingReports(
            @RequestParam(required = false) Long cursor) {
        return ResponseEntity.ok(reportService.getPendingReports(cursor));
    }

    @Override
    @GetMapping("/{reportId}/messages")
    public ResponseEntity<List<ChatRoomMessageResponse>> getReportedMessages(@PathVariable Long reportId) {
        List<ChatRoomMessageResponse> response = reportService.getReportedMessages(reportId);
        return ResponseEntity.ok(response);
    }

    @Override
    @PatchMapping("/{reportId}")
    public ResponseEntity<Void> handleReport(
            @PathVariable Long reportId, @Valid @RequestBody ReportHandleRequest request) {
        reportService.handleReport(reportId, request.getAccepted());
        return ResponseEntity.noContent().build();
    }
}
