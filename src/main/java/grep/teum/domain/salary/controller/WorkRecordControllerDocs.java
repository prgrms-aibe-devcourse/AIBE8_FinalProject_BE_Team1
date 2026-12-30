package grep.teum.domain.salary.controller;

import grep.teum.domain.salary.dto.request.WorkRecordRequest;
import grep.teum.domain.salary.dto.response.WorkRecordResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface WorkRecordControllerDocs {

    @Operation(
            summary = "내 한 달 근무 기록",
            description =
                    "month는 2026-12 모양이다. 날짜순으로 온다. 시각은 HH:mm 모양이고 아직 일하는 중이면 endTime이 null이다. 무급휴가면 unpaidLeave가 true이고 시각이 모두 null이다")
    ResponseEntity<List<WorkRecordResponse>> getMyRecords(LoginMember loginMember, YearMonth month);

    @Operation(
            summary = "하루 근무 기록 저장",
            description =
                    "그날의 실제 출근·퇴근 시각이다. 이미 있으면 새 값으로 바꾼다. 앞으로 올 날짜는 400이다. 아직 일하는 중이면 endTime을 비운다. 무급휴가면 unpaidLeave를 true로 보내고 시각을 비운다")
    ResponseEntity<Void> saveMyRecord(LoginMember loginMember, LocalDate workDate, WorkRecordRequest request);

    @Operation(summary = "하루 근무 기록 지우기", description = "기록이 없어도 204다")
    ResponseEntity<Void> deleteMyRecord(LoginMember loginMember, LocalDate workDate);
}
