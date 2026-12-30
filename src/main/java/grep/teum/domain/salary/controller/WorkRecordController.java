package grep.teum.domain.salary.controller;

import grep.teum.domain.salary.dto.request.WorkRecordRequest;
import grep.teum.domain.salary.dto.response.WorkRecordResponse;
import grep.teum.domain.salary.service.WorkRecordService;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/work-records")
@RequiredArgsConstructor
public class WorkRecordController implements WorkRecordControllerDocs {

    private final WorkRecordService workRecordService;

    @Override
    @GetMapping
    public ResponseEntity<List<WorkRecordResponse>> getMyRecords(
            @AuthenticationPrincipal LoginMember loginMember, @RequestParam YearMonth month) {
        List<WorkRecordResponse> records = workRecordService.getMyRecords(loginMember.memberId(), month);
        return ResponseEntity.ok(records);
    }

    @Override
    @PutMapping("/{workDate}")
    public ResponseEntity<Void> saveMyRecord(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable LocalDate workDate,
            @Valid @RequestBody WorkRecordRequest request) {
        workRecordService.saveMyRecord(loginMember.memberId(), workDate, request);
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/{workDate}")
    public ResponseEntity<Void> deleteMyRecord(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable LocalDate workDate) {
        workRecordService.deleteMyRecord(loginMember.memberId(), workDate);
        return ResponseEntity.noContent().build();
    }
}
