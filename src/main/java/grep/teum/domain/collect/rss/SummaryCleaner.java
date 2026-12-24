package grep.teum.domain.collect.rss;

import java.util.regex.Pattern;
import org.jsoup.Jsoup;

public final class SummaryCleaner {

    static final int COLUMN_MAX_LENGTH = 1000;
    private static final String ELLIPSIS = "…";
    private static final Pattern WORDPRESS_FOOTER =
            Pattern.compile("\\s*The post .+ (first appeared on|appeared first on) .+\\.$");

    private SummaryCleaner() {}

    public static String clean(String summary, String content, Integer maxLength) {
        String cleaned = clean(summary, maxLength);
        if (cleaned != null) return cleaned;

        return clean(content, maxLength);
    }

    public static String clean(String html, Integer maxLength) {
        if (html == null) return null;

        String text = Jsoup.parse(html).text().strip();
        text = WORDPRESS_FOOTER.matcher(text).replaceFirst("");
        int limit = maxLength == null ? COLUMN_MAX_LENGTH : Math.min(maxLength, COLUMN_MAX_LENGTH);
        text = cut(text, limit);

        if (text.isEmpty() || text.equals(ELLIPSIS)) return null;

        return text;
    }

    private static String cut(String text, int maxLength) {
        if (text.codePointCount(0, text.length()) <= maxLength) return text;

        String head = text.substring(0, text.offsetByCodePoints(0, maxLength - 1));
        return head.stripTrailing() + ELLIPSIS;
    }
}
