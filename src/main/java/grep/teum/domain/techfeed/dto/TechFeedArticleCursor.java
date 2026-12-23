package grep.teum.domain.techfeed.dto;

import grep.teum.domain.techfeed.entity.GeekNewsTag;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.enums.TechFeedSource;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;

/**
 * 구독한 글 목록에서 글 하나의 자리. 시각 · 출처 · id다. HN · GeekNews 글을 섞어 최신순으로 줄 때 커서로 쓴다.
 * 시각이 같으면 GeekNews 글이 먼저, 같은 출처 안에서는 id가 큰 글이 먼저다.
 * id는 출처마다 다르다. HN은 hn_item.id, GeekNews는 article.id다.
 */
public record TechFeedArticleCursor(LocalDateTime date, TechFeedSource source, Long id) {

    private static final String SEPARATOR = "|";
    private static final LocalDateTime LATEST_POSSIBLE = LocalDateTime.of(9999, 12, 31, 23, 59, 59);
    private static final List<TechFeedSource> SAME_TIME_ORDER =
            List.of(TechFeedSource.GEEKNEWS, TechFeedSource.HACKER_NEWS);

    public static final Comparator<TechFeedArticleCursor> LATEST_FIRST = Comparator.comparing(
                    TechFeedArticleCursor::date, Comparator.reverseOrder())
            .thenComparing(cursor -> SAME_TIME_ORDER.indexOf(cursor.source()))
            .thenComparing(TechFeedArticleCursor::id, Comparator.reverseOrder());

    public static TechFeedArticleCursor first() {
        return new TechFeedArticleCursor(LATEST_POSSIBLE, SAME_TIME_ORDER.getFirst(), Long.MAX_VALUE);
    }

    public static TechFeedArticleCursor from(HnItem item) {
        return new TechFeedArticleCursor(item.getPostedAt(), TechFeedSource.HACKER_NEWS, item.getId());
    }

    public static TechFeedArticleCursor from(GeekNewsTag tag) {
        return new TechFeedArticleCursor(tag.getPublishedAt(), TechFeedSource.GEEKNEWS, tag.getArticleId());
    }

    /**
     * 이 커서 시각과 같은 시각의 글 중, 주어진 출처에서 어디부터 읽을지 정하는 id 경계다. 이 값보다 작은 id만 읽는다.
     * 커서와 같은 출처면 커서 id, 커서보다 뒤에 오는 출처면 모두(MAX), 앞에 오는 출처면 이미 다 읽었으니 없음(MIN)이다.
     */
    public long idBoundFor(TechFeedSource target) {
        int order = Integer.compare(SAME_TIME_ORDER.indexOf(target), SAME_TIME_ORDER.indexOf(source));
        if (order == 0) {
            return id;
        }
        return order > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
    }

    public static TechFeedArticleCursor decode(String value) {
        if (value == null || value.isBlank()) {
            return first();
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|");
            if (parts.length != 3) {
                throw new BusinessException(ErrorCode.TECH_FEED_INVALID_CURSOR_EXCEPTION);
            }
            return new TechFeedArticleCursor(
                    LocalDateTime.parse(parts[0]), TechFeedSource.valueOf(parts[1]), Long.parseLong(parts[2]));
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new BusinessException(ErrorCode.TECH_FEED_INVALID_CURSOR_EXCEPTION);
        }
    }

    public String encode() {
        String raw = date + SEPARATOR + source.name() + SEPARATOR + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
