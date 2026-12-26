package grep.teum.domain.news.service.newsdata;

import grep.teum.domain.news.enums.Category;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "teum.newsdata")
public record NewsDataProperties(
        String language, Map<Category, String> categories, Map<Category, List<String>> titleWords) {

    public NewsDataProperties {
        categories = categories == null ? Map.of() : Map.copyOf(categories);
        titleWords = titleWords == null ? Map.of() : Map.copyOf(titleWords);
        validateNoEtc(categories);
        validateAllConfigured("categories", categories.keySet());
        validateAllConfigured("titleWords", categoriesWithWords(titleWords));
    }

    private static void validateNoEtc(Map<Category, String> categories) {
        if (categories.containsKey(Category.ETC)) {
            throw new BusinessException(
                    ErrorCode.NEWSDATA_ETC_CATEGORY_CONFIGURED_EXCEPTION, Map.of("categories", Category.ETC.name()));
        }
    }

    private static void validateAllConfigured(String property, Set<Category> configured) {

        List<Category> missing = Arrays.stream(Category.values())
                .filter(category -> category != Category.ETC)
                .filter(category -> !configured.contains(category))
                .toList();

        if (!missing.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.NEWSDATA_CATEGORY_NOT_CONFIGURED_EXCEPTION,
                    Map.of(property, missing.stream().map(Category::name).collect(Collectors.joining(","))));
        }
    }

    private static Set<Category> categoriesWithWords(Map<Category, List<String>> titleWords) {
        return titleWords.entrySet().stream()
                .filter(entry -> !entry.getValue().isEmpty())
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    public Optional<String> newsDataCategoryOf(Category category) {
        return Optional.ofNullable(categories.get(category));
    }

    public List<String> titleWordsOf(Category category) {
        return titleWords.getOrDefault(category, List.of());
    }
}
