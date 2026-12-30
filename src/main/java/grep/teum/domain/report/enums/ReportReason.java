package grep.teum.domain.report.enums;

/**
 * 신고 이유. 순서대로 욕설, 음란, 정치, 도배·광고, 개인정보, 저작권, 기타다.
 */
public enum ReportReason {
    ABUSE,
    OBSCENE,
    POLITICAL,
    SPAM,
    PRIVACY,
    COPYRIGHT,
    ETC
}
