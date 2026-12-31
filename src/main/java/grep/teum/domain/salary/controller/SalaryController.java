package grep.teum.domain.salary.controller;

import grep.teum.domain.salary.dto.request.SalaryRequest;
import grep.teum.domain.salary.dto.response.SalaryResponse;
import grep.teum.domain.salary.service.SalaryService;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/members/me/salary")
@RequiredArgsConstructor
public class SalaryController implements SalaryControllerDocs {

    private final SalaryService salaryService;

    @Override
    @GetMapping
    public ResponseEntity<SalaryResponse> getMySalary(@AuthenticationPrincipal LoginMember loginMember) {
        Optional<SalaryResponse> salary = salaryService.getMySalary(loginMember.memberId());
        return salary.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Override
    @PutMapping
    public ResponseEntity<Void> saveMySalary(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody SalaryRequest request) {
        salaryService.saveMySalary(loginMember.memberId(), request);
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping
    public ResponseEntity<Void> deleteMySalary(@AuthenticationPrincipal LoginMember loginMember) {
        salaryService.deleteMySalary(loginMember.memberId());
        return ResponseEntity.noContent().build();
    }
}
