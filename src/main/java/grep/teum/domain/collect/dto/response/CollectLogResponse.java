package grep.teum.domain.collect.dto.response;

import grep.teum.domain.collect.enums.CollectStatus;
import grep.teum.domain.collect.enums.TriggerType;
import java.time.LocalDateTime;

public record CollectLogResponse(
        CollectStatus status,
        TriggerType triggerType,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        int savedCount,
        int duplicateCount,
        int skippedCount,
        Integer callCount,
        String errorMessage) {}
