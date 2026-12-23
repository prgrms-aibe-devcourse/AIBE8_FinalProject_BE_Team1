package grep.teum.domain.collect.dto.response;

import grep.teum.domain.collect.enums.CollectStatus;
import grep.teum.domain.collect.enums.SourceDomain;
import java.time.LocalDateTime;

public record CollectStatusResponse(
        Long sourceId,
        String name,
        SourceDomain domain,
        boolean enabled,
        CollectStatus lastStatus,
        LocalDateTime lastStartedAt,
        LocalDateTime lastFinishedAt,
        String lastErrorMessage,
        LocalDateTime lastSuccessStartedAt) {}
