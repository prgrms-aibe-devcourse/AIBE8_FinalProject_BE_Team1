package grep.teum.domain.report.dto.response;

import grep.teum.domain.report.enums.SanctionType;
import java.time.LocalDateTime;

// count는 지금까지 받은 제재 수이고, 0이면 type도 null이다. suspendedUntil은 글쓰기가 정지되거나 채팅이 금지된 동안만 값이 있다
public record SanctionResponse(long count, SanctionType type, LocalDateTime suspendedUntil) {}
