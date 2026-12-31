package grep.teum.domain.salary.controller;

import grep.teum.domain.salary.dto.request.SalaryRequest;
import grep.teum.domain.salary.dto.response.SalaryResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface SalaryControllerDocs {

    @Operation(summary = "내 연봉과 근무 시간", description = "저장한 값이 없으면 204이고 본문이 없다. 시각은 HH:mm 모양이다")
    ResponseEntity<SalaryResponse> getMySalary(LoginMember loginMember);

    @Operation(summary = "내 연봉과 근무 시간 저장", description = "이미 저장했으면 새 값으로 바꾼다. 연봉은 세후 금액이고 원 단위다. 퇴근 시각은 출근 시각보다 늦어야 한다")
    ResponseEntity<Void> saveMySalary(LoginMember loginMember, SalaryRequest request);

    @Operation(summary = "내 연봉과 근무 시간 지우기", description = "저장한 값이 없어도 204다")
    ResponseEntity<Void> deleteMySalary(LoginMember loginMember);
}
