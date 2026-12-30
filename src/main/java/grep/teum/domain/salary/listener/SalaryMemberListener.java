package grep.teum.domain.salary.listener;

import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.domain.salary.service.SalaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SalaryMemberListener {

    private final SalaryService salaryService;

    @EventListener
    public void handle(MembersClearedEvent event) {
        salaryService.deleteSalariesByMemberIds(event.memberIds());
    }
}
