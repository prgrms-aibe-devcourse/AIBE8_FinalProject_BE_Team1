package grep.teum.domain.report.controller;

import grep.teum.domain.report.dto.request.ReportRequest;
import grep.teum.domain.report.dto.response.SanctionResponse;
import grep.teum.domain.report.service.ReportService;
import grep.teum.domain.report.service.SanctionService;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class ReportController implements ReportControllerDocs {

    private final ReportService reportService;
    private final SanctionService sanctionService;

    @Override
    @PostMapping("/reports")
    public ResponseEntity<Void> createReport(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody ReportRequest request) {
        reportService.createReport(loginMember.memberId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Override
    @GetMapping("/sanctions/me")
    public ResponseEntity<SanctionResponse> getMySanction(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(sanctionService.getMySanction(loginMember.memberId()));
    }
}
