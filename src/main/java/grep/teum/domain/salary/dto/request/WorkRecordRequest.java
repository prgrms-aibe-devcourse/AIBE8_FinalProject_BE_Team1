package grep.teum.domain.salary.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.AssertTrue;
import java.time.LocalTime;
import lombok.Getter;

@Getter
public class WorkRecordRequest {

    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    private boolean unpaidLeave;

    @AssertTrue(message = "출근 시각을 입력해 주세요.")
    private boolean isStartTimeFilled() {
        return unpaidLeave || startTime != null;
    }

    @AssertTrue(message = "무급휴가에는 출근과 퇴근 시각을 적을 수 없습니다.")
    private boolean isUnpaidLeaveWithoutTime() {
        return !unpaidLeave || (startTime == null && endTime == null);
    }

    @AssertTrue(message = "퇴근 시각은 출근 시각보다 늦어야 합니다.")
    private boolean isWorkTimeInOrder() {
        return startTime == null || endTime == null || endTime.isAfter(startTime);
    }
}
