package grep.teum.domain.report.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class ReportHandleRequest {

    @NotNull(message = "승인할지 기각할지 보내 주세요.")
    private Boolean accepted;
}
