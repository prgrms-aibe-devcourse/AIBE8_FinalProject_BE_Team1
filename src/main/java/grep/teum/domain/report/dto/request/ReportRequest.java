package grep.teum.domain.report.dto.request;

import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.enums.ReportTargetType;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class ReportRequest {

    @NotNull(message = "신고할 대상의 종류를 보내 주세요.")
    private ReportTargetType targetType;

    @NotNull(message = "신고할 대상을 보내 주세요.")
    private Long targetId;

    @NotNull(message = "신고 이유를 골라 주세요.")
    private ReportReason reason;
}
