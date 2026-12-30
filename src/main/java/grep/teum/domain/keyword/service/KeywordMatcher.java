package grep.teum.domain.keyword.service;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toSet;

import grep.teum.domain.keyword.dto.KeywordMatchResult;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.enums.KeywordType;
import grep.teum.domain.news.enums.Category;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class KeywordMatcher {

    private static final String SPACES_BETWEEN_LETTERS = "\\s*";
    private static final String NO_ENGLISH_LETTER_OR_DIGIT_BEFORE = "(?<![a-z0-9])";
    private static final String NO_ENGLISH_LETTER_OR_DIGIT_AFTER = "(?![a-z0-9])";

    private final List<CompiledKeyword> compiledKeywords;

    public KeywordMatcher(List<Keyword> keywords) {
        validateNoSharedSearchWords(
                keywords.stream().filter(keyword -> !keyword.isUserAdded()).toList());
        this.compiledKeywords = keywords.stream().map(CompiledKeyword::from).toList();
    }

    private static void validateNoSharedSearchWords(List<Keyword> keywords) {
        Map<String, Long> keywordIdBySearchWord = new HashMap<>();

        for (Keyword keyword : keywords) {
            searchWordsOf(keyword).forEach(searchWord -> {
                Long existingKeywordId = keywordIdBySearchWord.putIfAbsent(searchWord, keyword.getId());
                if (existingKeywordId != null && !existingKeywordId.equals(keyword.getId())) {
                    throw new BusinessException(
                            ErrorCode.KEYWORD_TERM_DUPLICATED_EXCEPTION, Map.of("term", searchWord));
                }
            });
        }
    }

    private static Stream<String> searchWordsOf(Keyword keyword) {
        return Stream.concat(Stream.of(keyword.getNormalizedWord()), keyword.getAliases().stream())
                .distinct();
    }

    public KeywordMatchResult match(String title, String summary) {
        List<String> articleTexts =
                Stream.of(title, summary).filter(Objects::nonNull).toList();
        List<CompiledKeyword> matchedKeywords = compiledKeywords.stream()
                .filter(compiledKeyword -> compiledKeyword.appearsIn(articleTexts))
                .toList();

        List<CompiledKeyword> matchedSystemKeywords = matchedKeywords.stream()
                .filter(matchedKeyword -> !matchedKeyword.userAdded())
                .toList();

        return new KeywordMatchResult(
                matchedKeywords.stream().map(CompiledKeyword::keywordId).collect(toSet()),
                matchedSystemKeywords.stream().map(CompiledKeyword::category).collect(toSet()),
                matchedSystemKeywords.stream()
                        .anyMatch(matchedKeyword -> matchedKeyword.type() == KeywordType.COLLECT));
    }

    public boolean matches(String title, String summary) {
        return !match(title, summary).keywordIds().isEmpty();
    }

    private record CompiledKeyword(
            Long keywordId, KeywordType type, Category category, boolean userAdded, List<Pattern> patterns) {

        static CompiledKeyword from(Keyword keyword) {
            return new CompiledKeyword(
                    keyword.getId(),
                    keyword.getType(),
                    keyword.getCategory(),
                    keyword.isUserAdded(),
                    searchWordsOf(keyword).map(CompiledKeyword::toPattern).toList());
        }

        private static Pattern toPattern(String searchWord) {
            String lettersAllowingSpaces = searchWord
                    .codePoints()
                    .mapToObj(Character::toString)
                    .map(Pattern::quote)
                    .collect(joining(SPACES_BETWEEN_LETTERS));

            if (containsKorean(searchWord)) {
                return Pattern.compile(lettersAllowingSpaces, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            }
            return Pattern.compile(
                    NO_ENGLISH_LETTER_OR_DIGIT_BEFORE + lettersAllowingSpaces + NO_ENGLISH_LETTER_OR_DIGIT_AFTER,
                    Pattern.CASE_INSENSITIVE);
        }

        private static boolean containsKorean(String searchWord) {
            return searchWord
                    .codePoints()
                    .anyMatch(codePoint -> Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HANGUL);
        }

        boolean appearsIn(List<String> articleTexts) {
            return articleTexts.stream()
                    .anyMatch(articleText -> patterns.stream()
                            .anyMatch(pattern -> pattern.matcher(articleText).find()));
        }
    }
}
