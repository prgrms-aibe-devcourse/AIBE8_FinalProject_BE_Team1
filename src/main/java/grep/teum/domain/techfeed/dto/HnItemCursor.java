package grep.teum.domain.techfeed.dto;

import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;

/**
 * 키워드별 HN 글 목록의 커서. 마지막 글의 작성 시각과 id다. 작성 시각이 같은 글이 있어도 빠지거나 겹치지 않게 id를 함께 쓴다.
 */
public record HnItemCursor(LocalDateTime postedAt, Long id) {

    private static final String SEPARATOR = "|";
    private static final LocalDateTime LATEST_POSSIBLE = LocalDateTime.of(9999, 12, 31, 23, 59, 59);

    public static HnItemCursor first() {
        return new HnItemCursor(LATEST_POSSIBLE, Long.MAX_VALUE);
    }

    public static HnItemCursor from(HnItem item) {
        return new HnItemCursor(item.getPostedAt(), item.getId());
    }

    public static HnItemCursor decode(String value) {
        if (value == null || value.isBlank()) {
            return first();
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|");
            if (parts.length != 2) {
                throw new BusinessException(ErrorCode.TECH_FEED_INVALID_CURSOR_EXCEPTION);
            }
            return new HnItemCursor(LocalDateTime.parse(parts[0]), Long.parseLong(parts[1]));
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new BusinessException(ErrorCode.TECH_FEED_INVALID_CURSOR_EXCEPTION);
        }
    }

    public String encode() {
        String raw = postedAt + SEPARATOR + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
