package grep.teum.domain.report.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 제재 단계. 승인된 신고가 쌓일수록 다음 단계가 되고, 세 번째부터는 계속 7일이다.
 */
@Getter
@RequiredArgsConstructor
public enum SanctionType {
    WARNING(0),
    THREE_DAYS(3),
    SEVEN_DAYS(7);

    private final int suspensionDays;

    // previousCount는 이미 받은 제재 수
    public static SanctionType next(long previousCount) {
        return values()[(int) Math.min(previousCount, values().length - 1)];
    }
}
