package grep.teum.domain.techfeed.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 테크 피드 글의 출처. 구독한 글 목록은 출처를 섞어 주므로 글마다 출처 이름(label)을 담는다.
 */
@Getter
@RequiredArgsConstructor
public enum TechFeedSource {
    HACKER_NEWS("Hacker News"),
    GEEKNEWS("GeekNews");

    private final String label;
}
