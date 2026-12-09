package com.readme.domain.keyword.service;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toSet;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.entity.KeywordType;
import com.readme.domain.news.entity.Category;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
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
        validateNoSharedSearchWords(keywords);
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

        return new KeywordMatchResult(
                matchedKeywords.stream().map(CompiledKeyword::keywordId).collect(toSet()),
                matchedKeywords.stream().map(CompiledKeyword::category).collect(toSet()),
                matchedKeywords.stream().anyMatch(matchedKeyword -> matchedKeyword.type() == KeywordType.COLLECT));
    }

    private record CompiledKeyword(Long keywordId, KeywordType type, Category category, List<Pattern> patterns) {

        static CompiledKeyword from(Keyword keyword) {
            return new CompiledKeyword(
                    keyword.getId(),
                    keyword.getType(),
                    keyword.getCategory(),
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
