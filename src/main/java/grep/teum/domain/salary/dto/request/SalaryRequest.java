package grep.teum.domain.salary.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalTime;
import lombok.Getter;

@Getter
public class SalaryRequest {

    @NotNull(message = "연봉을 입력해 주세요.")
    @Positive(message = "연봉은 1원 이상으로 입력해 주세요.")
    @Max(value = 100_000_000_000L, message = "연봉은 1,000억 원 이하로 입력해 주세요.")
    private Long annualSalary;

    @NotNull(message = "출근 시각을 입력해 주세요.")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime workStartTime;

    @NotNull(message = "퇴근 시각을 입력해 주세요.")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime workEndTime;

    @AssertTrue(message = "퇴근 시각은 출근 시각보다 늦어야 합니다.")
    private boolean isWorkTimeInOrder() {
        return workStartTime == null || workEndTime == null || workEndTime.isAfter(workStartTime);
    }
}
