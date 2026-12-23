package grep.teum.domain.news.service.event;

import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "teum.news")
public record PublisherGradeProperties(Map<Integer, List<String>> publisherGrades) {

    public static final int UNKNOWN_GRADE = 4;

    public PublisherGradeProperties {
        publisherGrades = publisherGrades == null ? Map.of() : Map.copyOf(publisherGrades);
        validateNoDuplicate(publisherGrades);
    }

    public int gradeOf(String domain) {
        return publisherGrades.entrySet().stream()
                .filter(entry -> entry.getValue().contains(domain))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(UNKNOWN_GRADE);
    }

    public boolean isGraded(String domain) {
        return gradeOf(domain) != UNKNOWN_GRADE;
    }

    private static void validateNoDuplicate(Map<Integer, List<String>> publisherGrades) {
        List<String> duplicated = publisherGrades.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()))
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue() > 1)
                .map(Map.Entry::getKey)
                .sorted()
                .toList();

        if (!duplicated.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.NEWS_PUBLISHER_GRADE_DUPLICATED_EXCEPTION,
                    Map.of("domains", String.join(",", duplicated)));
        }
    }
}
