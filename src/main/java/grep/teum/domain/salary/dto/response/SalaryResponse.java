package grep.teum.domain.salary.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import grep.teum.domain.salary.entity.MemberSalary;
import java.time.LocalTime;

public record SalaryResponse(
        Long annualSalary,
        @JsonFormat(pattern = "HH:mm") LocalTime workStartTime,
        @JsonFormat(pattern = "HH:mm") LocalTime workEndTime) {

    public static SalaryResponse from(MemberSalary salary) {
        return new SalaryResponse(salary.getAnnualSalary(), salary.getWorkStartTime(), salary.getWorkEndTime());
    }
}
