package grep.teum.domain.report.listener;

import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.domain.report.service.ReportService;
import grep.teum.domain.report.service.SanctionService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 탈퇴한 지 2주가 지난 회원의 제재와, 그 회원이 쓴 글을 복사해 둔 신고를 지운다. 회원 정리와 같은 트랜잭션에서 돈다.
 */
@Component
@RequiredArgsConstructor
public class ReportMemberListener {

    private final ReportService reportService;
    private final SanctionService sanctionService;

    @EventListener
    public void handle(MembersClearedEvent event) {
        reportService.deleteReportsByReportedMemberIds(event.memberIds());
        sanctionService.deleteSanctionsByMemberIds(event.memberIds());
    }
}
