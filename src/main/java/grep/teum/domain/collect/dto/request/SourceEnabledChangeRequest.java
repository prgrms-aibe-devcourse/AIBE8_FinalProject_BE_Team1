package grep.teum.domain.collect.dto.request;

import jakarta.validation.constraints.NotNull;

public record SourceEnabledChangeRequest(
        @NotNull(message = "사용 여부를 입력해 주세요.") Boolean enabled) {}
