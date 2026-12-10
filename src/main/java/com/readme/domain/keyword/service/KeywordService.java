package com.readme.domain.keyword.service;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import com.readme.domain.keyword.dto.KeywordSeed;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.keyword.repository.KeywordRepository;
import com.readme.domain.news.enums.Category;
import java.util.List;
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

    private KeywordMatcher keywordMatcher;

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
        keywordMatcher = new KeywordMatcher(keywordRepository.findAllWithAliases());
    }

    public KeywordMatchResult match(String title, String summary) {
        return keywordMatcher.match(title, summary);
    }

    public List<String> findCollectWords(Category category) {
        return keywordRepository.findDisplayWords(KeywordType.COLLECT, category);
    }
}
