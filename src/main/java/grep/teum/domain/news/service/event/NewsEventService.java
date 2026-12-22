package grep.teum.domain.news.service.event;

import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.entity.NewsEvent;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.mapper.NewsMapper;
import grep.teum.domain.news.repository.NewsEventRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsEventService {

    private static final Duration WINDOW = Duration.ofHours(24);
    private static final int MIN_COMMON = 2;
    private static final double MIN_RATIO = 0.4;
    private static final int REP_NOUNS_MAX_LENGTH = 500;
    private static final String NOUN_DELIMITER = " ";
    private static final Set<String> GENERIC_NOUNS = Set.of("투자", "유치", "시리즈", "출시", "선정", "지원", "확대");

    private final NewsEventRepository newsEventRepository;
    private final TitleNounExtractor titleNounExtractor;
    private final NewsMapper newsMapper;

    @Transactional
    public void assign(NewsArticle article, String title) {
        if (article.getBlock() != Block.NEWS) {
            return;
        }

        Set<String> nouns = titleNounExtractor.extract(title);
        Set<String> keyNouns = withoutGeneric(nouns);

        if (keyNouns.size() < MIN_COMMON) {
            return;
        }

        Optional<NewsEvent> matched = findBestMatch(article.getBlock(), keyNouns);

        if (matched.isPresent()) {
            article.joinEvent(matched.get());
            return;
        }

        NewsEvent event = newsEventRepository.save(newsMapper.toNewsEvent(article.getBlock(), toRepNouns(nouns)));
        article.startEvent(event);
    }

    private Optional<NewsEvent> findBestMatch(Block block, Set<String> keyNouns) {
        LocalDateTime since = LocalDateTime.now().minus(WINDOW);

        return newsEventRepository.findAllByBlockAndCreatedAtAfter(block, since).stream()
                .map(event -> EventMatch.of(event, keyNouns, withoutGeneric(toNounSet(event.getRepNouns()))))
                .filter(match -> match.common() >= MIN_COMMON && match.ratio() >= MIN_RATIO)
                .max(Comparator.comparingDouble(EventMatch::ratio)
                        .thenComparing(EventMatch::common)
                        .thenComparing(match -> match.event().getId(), Comparator.reverseOrder()))
                .map(EventMatch::event);
    }

    private Set<String> withoutGeneric(Set<String> nouns) {
        return nouns.stream().filter(noun -> !GENERIC_NOUNS.contains(noun)).collect(Collectors.toSet());
    }

    private String toRepNouns(Set<String> nouns) {
        StringBuilder repNouns = new StringBuilder();

        for (String noun : new TreeSet<>(nouns)) {
            int delimiterLength = repNouns.isEmpty() ? 0 : NOUN_DELIMITER.length();
            int nextLength = repNouns.length() + delimiterLength + noun.length();

            if (nextLength > REP_NOUNS_MAX_LENGTH) {
                break;
            }

            if (!repNouns.isEmpty()) {
                repNouns.append(NOUN_DELIMITER);
            }

            repNouns.append(noun);
        }

        return repNouns.toString();
    }

    private Set<String> toNounSet(String repNouns) {
        return Set.of(repNouns.split(NOUN_DELIMITER));
    }

    private record EventMatch(NewsEvent event, int common, double ratio) {

        static EventMatch of(NewsEvent event, Set<String> nouns, Set<String> eventNouns) {
            Set<String> common = new HashSet<>(nouns);
            common.retainAll(eventNouns);

            int smaller = Math.min(nouns.size(), eventNouns.size());
            double ratio = smaller == 0 ? 0 : (double) common.size() / smaller;

            return new EventMatch(event, common.size(), ratio);
        }
    }
}
