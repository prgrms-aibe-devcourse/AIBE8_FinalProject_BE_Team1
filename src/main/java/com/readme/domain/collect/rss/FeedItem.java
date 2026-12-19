package com.readme.domain.collect.rss;

import java.time.LocalDateTime;

/**
 * RSS·Atom 피드에서 꺼낸 글 하나. summary와 content는 피드의 HTML 그대로이고 정제는 저장 전에 한다.
 * publishedAt은 서울 시각이고 피드에 발행·수정 시각이 모두 없으면 null이다.
 */
public record FeedItem(
        String guid, String title, String summary, String content, String link, LocalDateTime publishedAt) {}
