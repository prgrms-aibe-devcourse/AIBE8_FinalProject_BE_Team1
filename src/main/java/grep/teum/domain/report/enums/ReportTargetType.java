package grep.teum.domain.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReportTargetType {
    POST(3),
    COMMENT(3),
    CHAT_MESSAGE(5);

    // 처리하지 않은 신고가 이만큼 쌓이면 관리자가 보기 전에 가린다
    private final int hideCount;
}
