package grep.teum.domain.news.dto.newsdata;

import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record NewsDataQuery(String category, String language, String titleKeywords, LocalDateTime fromDate) {

    static final int TITLE_KEYWORDS_MAX_LENGTH = 100;
    private static final String OR = " OR ";

    public static NewsDataQuery of(String category, String language, List<String> titleWords, LocalDateTime fromDate) {

        String titleKeywords = titleWords.stream().map(NewsDataQuery::toTerm).collect(Collectors.joining(OR));

        if (titleKeywords.length() > TITLE_KEYWORDS_MAX_LENGTH) {
            throw new BusinessException(
                    ErrorCode.NEWSDATA_TITLE_KEYWORDS_TOO_LONG_EXCEPTION,
                    Map.of("category", category, "length", String.valueOf(titleKeywords.length())));
        }
        return new NewsDataQuery(category, language, titleKeywords, fromDate);
    }

    private static String toTerm(String word) {

        if (word.chars().anyMatch(Character::isWhitespace)) {
            return "\"" + word + "\"";
        }
        return word;
    }
}
