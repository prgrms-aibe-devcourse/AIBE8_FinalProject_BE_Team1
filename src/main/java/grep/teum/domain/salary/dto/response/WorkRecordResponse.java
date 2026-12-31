package grep.teum.domain.salary.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import grep.teum.domain.salary.entity.WorkRecord;
import java.time.LocalDate;
import java.time.LocalTime;

public record WorkRecordResponse(
        LocalDate workDate,
        @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @JsonFormat(pattern = "HH:mm") LocalTime endTime,
        boolean unpaidLeave) {

    public static WorkRecordResponse from(WorkRecord record) {
        return new WorkRecordResponse(
                record.getWorkDate(), record.getStartTime(), record.getEndTime(), record.isUnpaidLeave());
    }
}
