package com.readme.domain.keyword.service;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import com.readme.domain.keyword.dto.KeywordSeed;
import com.readme.domain.keyword.dto.response.KeywordFileResponse;
import com.readme.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.keyword.mapper.KeywordMapper;
import com.readme.domain.keyword.repository.KeywordRepository;
import com.readme.domain.news.enums.Category;
import java.text.Collator;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KeywordService {

    private final KeywordRepository keywordRepository;
    private final KeywordMapper keywordMapper;

    private KeywordMatcher keywordMatcher;
    private List<KeywordFileResponse> keywordFile;

    @Transactional
    public void seed(List<KeywordSeed> seeds) {
        Map<String, Keyword> existing = keywordRepository.findAllWithAliases().stream()
                .collect(Collectors.toMap(Keyword::getNormalizedWord, Function.identity()));

        for (KeywordSeed seed : seeds) {
            Keyword keyword = existing.get(Keyword.normalize(seed.word()));

            if (keyword == null) {
                keyword = keywordRepository.save(new Keyword(seed.word(), seed.type(), seed.category()));
            }
            seed.aliases().forEach(keyword::addAlias);
        }
    }

    public void loadMatcher() {
        List<Keyword> keywords = keywordRepository.findAllWithAliases();
        keywordMatcher = new KeywordMatcher(keywords);
        keywordFile = toKeywordFile(keywords);
    }

    private List<KeywordFileResponse> toKeywordFile(List<Keyword> keywords) {
        Comparator<String> koreanOrder = Collator.getInstance(Locale.KOREAN)::compare;
        Map<Category, List<KeywordItem>> keywordItemsByCategory = keywords.stream()
                .sorted(Comparator.comparing(Keyword::getDisplayWord, koreanOrder))
                .collect(Collectors.groupingBy(
                        Keyword::getCategory,
                        () -> new EnumMap<>(Category.class),
                        Collectors.mapping(keywordMapper::toKeywordItem, Collectors.toList())));

        return keywordItemsByCategory.entrySet().stream()
                .map(entry -> new KeywordFileResponse(entry.getKey(), entry.getValue()))
                .toList();
    }

    public KeywordMatchResult match(String title, String summary) {
        return keywordMatcher.match(title, summary);
    }

    public List<KeywordFileResponse> getKeywordFile() {
        return keywordFile;
    }

    public List<String> findCollectWords(Category category) {
        return keywordRepository.findDisplayWords(KeywordType.COLLECT, category);
    }
}
