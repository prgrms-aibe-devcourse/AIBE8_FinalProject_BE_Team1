package grep.teum.domain.salary.listener;

import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.domain.salary.service.SalaryService;
import grep.teum.domain.salary.service.WorkRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SalaryMemberListener {

    private final SalaryService salaryService;
    private final WorkRecordService workRecordService;

    @EventListener
    public void handle(MembersClearedEvent event) {
        salaryService.deleteSalariesByMemberIds(event.memberIds());
        workRecordService.deleteRecordsByMemberIds(event.memberIds());
    }
}
