package grep.teum.domain.keyword.service;

import grep.teum.domain.keyword.dto.KeywordMatchResult;
import grep.teum.domain.keyword.dto.KeywordRegisteredEvent;
import grep.teum.domain.keyword.dto.KeywordSeed;
import grep.teum.domain.keyword.dto.response.KeywordFileResponse;
import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.mapper.KeywordMapper;
import grep.teum.domain.keyword.repository.KeywordRepository;
import grep.teum.domain.news.enums.Category;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.text.Collator;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KeywordService {

    private static final int MIN_WORD_LENGTH = 2;
    private static final int MAX_WORD_LENGTH = 20;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final KeywordRepository keywordRepository;
    private final KeywordMapper keywordMapper;
    private final ApplicationEventPublisher eventPublisher;

    private volatile KeywordMatcher keywordMatcher;
    private volatile List<KeywordFileResponse> keywordFile;

    @Transactional
    public void seed(List<KeywordSeed> seeds) {
        Map<String, Keyword> existing = keywordRepository.findAllWithAliases().stream()
                .collect(Collectors.toMap(Keyword::getNormalizedWord, Function.identity()));

        for (KeywordSeed seed : seeds) {
            Keyword keyword = existing.get(Keyword.normalize(seed.word()));

            if (keyword == null) {
                keyword = keywordRepository.save(keywordMapper.toKeyword(seed));
            }
            seed.aliases().forEach(keyword::addAlias);
        }
    }

    @Transactional
    public Keyword findOrRegister(String word) {
        String normalizedWord = Keyword.normalize(word);
        return keywordRepository.findByWord(normalizedWord).orElseGet(() -> register(word.strip(), normalizedWord));
    }

    private Keyword register(String displayWord, String normalizedWord) {
        validateNewWord(normalizedWord);

        boolean created =
                keywordRepository.createUserKeywordIfAbsent(displayWord, normalizedWord, LocalDateTime.now(SEOUL)) == 1;
        Keyword keyword =
                keywordRepository.findByNormalizedWordForUpdate(normalizedWord).orElseThrow();

        if (created) {
            eventPublisher.publishEvent(new KeywordRegisteredEvent(keyword.getId()));
        }
        return keyword;
    }

    private static void validateNewWord(String normalizedWord) {
        if (normalizedWord.length() < MIN_WORD_LENGTH || normalizedWord.length() > MAX_WORD_LENGTH) {
            throw new BusinessException(ErrorCode.KEYWORD_LENGTH_INVALID_EXCEPTION);
        }
        if (normalizedWord.codePoints().noneMatch(Character::isLetter)) {
            throw new BusinessException(ErrorCode.KEYWORD_LETTER_REQUIRED_EXCEPTION);
        }
    }

    public List<Keyword> findKeywords(List<Long> keywordIds) {
        return keywordRepository.findAllById(keywordIds);
    }

    public KeywordMatcher getMatcherOf(Long keywordId) {
        Keyword keyword = keywordRepository
                .findById(keywordId)
                .orElseThrow(() -> new BusinessException(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION));
        return new KeywordMatcher(List.of(keyword));
    }

    public synchronized void loadMatcher() {
        List<Keyword> keywords = keywordRepository.findAllWithAliases();
        keywordMatcher = new KeywordMatcher(keywords);
        keywordFile = toKeywordFile(keywords);
    }

    private List<KeywordFileResponse> toKeywordFile(List<Keyword> keywords) {
        Comparator<String> koreanOrder = Collator.getInstance(Locale.KOREAN)::compare;
        Map<Category, List<KeywordItem>> keywordItemsByCategory = keywords.stream()
                .filter(keyword -> !keyword.isUserAdded())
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
}
