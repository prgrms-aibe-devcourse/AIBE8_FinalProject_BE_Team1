package grep.teum.domain.salary.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import lombok.Getter;

@Getter
public class WorkRecordRequest {

    @NotNull(message = "출근 시각을 입력해 주세요.")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    @AssertTrue(message = "퇴근 시각은 출근 시각보다 늦어야 합니다.")
    private boolean isWorkTimeInOrder() {
        return startTime == null || endTime == null || endTime.isAfter(startTime);
    }
}
