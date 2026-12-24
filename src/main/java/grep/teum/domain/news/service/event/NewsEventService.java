package grep.teum.domain.news.service.event;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.entity.NewsEvent;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.mapper.NewsMapper;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.repository.NewsEventRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(PublisherGradeProperties.class)
@Transactional(readOnly = true)
public class NewsEventService {

    private static final Duration WINDOW = Duration.ofHours(24);
    private static final int MIN_COMMON = 2;
    private static final double MIN_RATIO = 0.4;
    private static final int REP_NOUNS_MAX_LENGTH = 500;
    private static final String NOUN_DELIMITER = " ";
    private static final Set<String> GENERIC_NOUNS = Set.of(
            "투자", "유치", "시리즈", "출시", "선정", "지원", "확대", "ai", "기술", "사업", "개발", "산업", "내년", "전망", "관리", "시스템", "전환",
            "활용", "실무", "데이터", "센터", "플랫", "피지컬");
    private static final Comparator<RepCandidate> BETTER_FIRST = Comparator.comparingInt(RepCandidate::grade)
            .thenComparing(RepCandidate::hasSummary, Comparator.reverseOrder())
            .thenComparing(candidate -> candidate.article().getPublishedAt())
            .thenComparing(candidate -> candidate.article().getArticleId());

    private final NewsEventRepository newsEventRepository;
    private final NewsArticleRepository newsArticleRepository;
    private final ArticleService articleService;
    private final PublisherGradeProperties publisherGradeProperties;
    private final TitleNounExtractor titleNounExtractor;
    private final NewsMapper newsMapper;

    @Transactional
    public void assign(NewsArticle article, String title, String summary) {
        if (article.getBlock() != Block.NEWS) {
            return;
        }

        Set<String> nouns = titleNounExtractor.extract(title);
        Set<String> keyNouns = withoutGeneric(nouns);

        if (keyNouns.size() < MIN_COMMON) {
            return;
        }

        Optional<EventMatch> matched = findBestMatch(article.getBlock(), keyNouns);

        if (matched.isPresent()) {
            join(article, title, summary, nouns, matched.get());
            return;
        }

        NewsEvent event = newsEventRepository.save(newsMapper.toNewsEvent(article.getBlock(), toRepNouns(nouns)));
        article.startEvent(event);
    }

    @Transactional
    public void reselectRepresentatives() {
        for (NewsEvent event : newsEventRepository.findAllWithoutRepresentative()) {
            List<NewsArticle> members = newsArticleRepository.findAllByEvent(event);
            Map<Long, ArticleContent> contents = findContents(members);

            NewsArticle best = members.stream()
                    .map(member -> toCandidate(member, summaryOf(contents, member)))
                    .min(BETTER_FIRST)
                    .map(RepCandidate::article)
                    .orElseThrow();

            best.promote();
            replaceRepNouns(event, null, best, titleNounExtractor.extract(titleOf(contents, best)));
        }
    }

    @Transactional
    public int deleteEmptyEvents() {
        return newsEventRepository.deleteAllEmpty();
    }

    private void join(NewsArticle article, String title, String summary, Set<String> nouns, EventMatch match) {
        NewsEvent event = match.event();
        article.joinEvent(event);
        log.info(
                "사건 합류 eventId={} articleId={} title={} repNouns=[{}] common=[{}]",
                event.getId(),
                article.getArticleId(),
                title,
                event.getRepNouns(),
                String.join(NOUN_DELIMITER, new TreeSet<>(match.common())));
        Optional<NewsArticle> current = newsArticleRepository.findRepresentative(event);

        if (current.isPresent() && !isBetter(article, summary, current.get())) {
            return;
        }

        current.ifPresent(NewsArticle::demote);
        article.promote();
        replaceRepNouns(event, current.map(NewsArticle::getArticleId).orElse(null), article, nouns);
    }

    private boolean isBetter(NewsArticle challenger, String challengerSummary, NewsArticle current) {
        Map<Long, ArticleContent> contents = findContents(List.of(current));
        RepCandidate challengerCandidate = toCandidate(challenger, challengerSummary);
        RepCandidate currentCandidate = toCandidate(current, summaryOf(contents, current));
        return BETTER_FIRST.compare(challengerCandidate, currentCandidate) < 0;
    }

    private Map<Long, ArticleContent> findContents(List<NewsArticle> articles) {
        List<Long> articleIds = articles.stream().map(NewsArticle::getArticleId).toList();

        return articleService.findArticleContents(articleIds).stream()
                .collect(Collectors.toMap(ArticleContent::id, Function.identity()));
    }

    private String summaryOf(Map<Long, ArticleContent> contents, NewsArticle article) {
        ArticleContent content = contents.get(article.getArticleId());
        return content == null ? null : content.summary();
    }

    private String titleOf(Map<Long, ArticleContent> contents, NewsArticle article) {
        ArticleContent content = contents.get(article.getArticleId());
        return content == null ? "" : content.title();
    }

    private RepCandidate toCandidate(NewsArticle article, String summary) {
        String domain = article.getPublisherDomain();

        if (!publisherGradeProperties.isGraded(domain)) {
            log.info("등급표에 없는 언론사 도메인 domain={} articleId={}", domain, article.getArticleId());
        }

        return new RepCandidate(
                article, publisherGradeProperties.gradeOf(domain), summary != null && !summary.isBlank());
    }

    private void replaceRepNouns(
            NewsEvent event, Long previousArticleId, NewsArticle representative, Set<String> nouns) {
        String previousRepNouns = event.getRepNouns();
        event.changeRepNouns(toRepNouns(nouns));
        log.info(
                "사건 대표 변경 eventId={} from={} to={} repNouns=[{}] -> [{}]",
                event.getId(),
                previousArticleId,
                representative.getArticleId(),
                previousRepNouns,
                event.getRepNouns());
    }

    private Optional<EventMatch> findBestMatch(Block block, Set<String> keyNouns) {
        LocalDateTime since = LocalDateTime.now().minus(WINDOW);

        return newsEventRepository.findAllByBlockAndCreatedAtAfter(block, since).stream()
                .map(event -> EventMatch.of(event, keyNouns, withoutGeneric(toNounSet(event.getRepNouns()))))
                .filter(match -> match.common().size() >= MIN_COMMON && match.ratio() >= MIN_RATIO)
                .max(Comparator.comparingDouble(EventMatch::ratio)
                        .thenComparing(match -> match.common().size())
                        .thenComparing(match -> match.event().getId(), Comparator.reverseOrder()));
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

    private record EventMatch(NewsEvent event, Set<String> common, double ratio) {

        static EventMatch of(NewsEvent event, Set<String> nouns, Set<String> eventNouns) {
            Set<String> common = new HashSet<>(nouns);
            common.retainAll(eventNouns);

            int smaller = Math.min(nouns.size(), eventNouns.size());
            double ratio = smaller == 0 ? 0 : (double) common.size() / smaller;

            return new EventMatch(event, common, ratio);
        }
    }

    private record RepCandidate(NewsArticle article, int grade, boolean hasSummary) {}
}
