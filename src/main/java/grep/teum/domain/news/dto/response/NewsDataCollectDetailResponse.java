package grep.teum.domain.news.dto.response;

import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.enums.NewsDataStopReason;
import java.time.LocalDateTime;

public record NewsDataCollectDetailResponse(
        Long collectLogId,
        Category category,
        int fetchedCount,
        int savedCount,
        int duplicateCount,
        int skippedCount,
        int usedCredits,
        NewsDataStopReason stopReason,
        LocalDateTime createdAt) {}
