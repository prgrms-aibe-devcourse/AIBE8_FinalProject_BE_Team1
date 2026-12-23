package grep.teum.domain.techfeed.service;

import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.service.ArticleService;
import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.dto.TechFeedArticleCursor;
import grep.teum.domain.techfeed.dto.TechFeedSubscribeResult;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribedBlockResponse;
import grep.teum.domain.techfeed.entity.GeekNewsTag;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.entity.TechFeedSubscription;
import grep.teum.domain.techfeed.enums.TechFeedSource;
import grep.teum.domain.techfeed.mapper.GeekNewsMapper;
import grep.teum.domain.techfeed.mapper.HnItemMapper;
import grep.teum.domain.techfeed.repository.GeekNewsTagRepository;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.domain.techfeed.repository.HnItemTagRepository;
import grep.teum.domain.techfeed.repository.TechFeedSubscriptionRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TechFeedSubscriptionService {

    private static final int LIMIT = 10;
    private static final int BLOCK_SIZE = 5;
    private static final int PAGE_SIZE = 20;

    private final TechFeedSubscriptionRepository techFeedSubscriptionRepository;
    private final HnItemRepository hnItemRepository;
    private final HnItemTagRepository hnItemTagRepository;
    private final GeekNewsTagRepository geekNewsTagRepository;
    private final KeywordService keywordService;
    private final ArticleService articleService;
    private final HnItemMapper hnItemMapper;
    private final GeekNewsMapper geekNewsMapper;

    /**
     * 키워드 파일에 있는 단어만 구독한다. 이미 구독했으면 그대로 성공으로 본다 (빠른 두 번 클릭).
     * 10개 한도는 저장 전에 개수를 세서 막는다. 거의 동시에 두 키워드를 구독하면 11개가 될 수 있지만 받아들인다 (#214).
     */
    @Transactional
    public TechFeedSubscribeResult subscribe(Long memberId, String word) {
        KeywordItem keyword = findKeyword(word);

        if (techFeedSubscriptionRepository.existsByMemberIdAndKeywordId(memberId, keyword.keywordId())) {
            return new TechFeedSubscribeResult(keyword.keywordId(), keyword.word(), false);
        }
        if (techFeedSubscriptionRepository.countByMemberId(memberId) >= LIMIT) {
            throw new BusinessException(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
        }
        techFeedSubscriptionRepository.save(new TechFeedSubscription(memberId, keyword.keywordId()));
        return new TechFeedSubscribeResult(keyword.keywordId(), keyword.word(), true);
    }

    @Transactional
    public void unsubscribe(Long memberId, Long keywordId) {
        techFeedSubscriptionRepository.deleteByMemberIdAndKeywordId(memberId, keywordId);
    }

    public MyTechFeedSubscriptionsResponse getMySubscriptions(Long memberId) {
        return new MyTechFeedSubscriptionsResponse(LIMIT, findSubscribedKeywords(memberId));
    }

    /**
     * 구독한 키워드마다 그 키워드가 붙은 글 전체 수와 최신 글 5개를 준다. 순서는 내 구독 목록과 같다.
     * HN · GeekNews 글을 섞어 최신순으로 준다.
     */
    public List<TechFeedSubscribedBlockResponse> getSubscribedBlocks(Long memberId) {
        TechFeedArticleCursor first = TechFeedArticleCursor.first();
        return findSubscribedKeywords(memberId).stream()
                .map(keyword -> new TechFeedSubscribedBlockResponse(
                        keyword.keywordId(),
                        keyword.word(),
                        hnItemTagRepository.countByKeywordId(keyword.keywordId())
                                + geekNewsTagRepository.countByKeywordId(keyword.keywordId()),
                        findKeywordArticles(keyword.keywordId(), first, BLOCK_SIZE)
                                .items()))
                .toList();
    }

    /**
     * 구독한 키워드 하나가 붙은 글 전체를 최신순으로 20개씩 준다. 틀린 커서는 400, 구독하지 않은 키워드는 404다.
     */
    public CursorResponse<TechFeedArticleResponse> getKeywordArticles(Long memberId, Long keywordId, String cursor) {
        TechFeedArticleCursor current = TechFeedArticleCursor.decode(cursor);
        if (!techFeedSubscriptionRepository.existsByMemberIdAndKeywordId(memberId, keywordId)) {
            throw new BusinessException(ErrorCode.TECH_FEED_SUBSCRIPTION_NOT_FOUND_EXCEPTION);
        }
        return findKeywordArticles(keywordId, current, PAGE_SIZE);
    }

    /**
     * 두 출처에서 커서 뒤의 글을 각각 size + 1개까지 읽고, 최신순으로 합쳐 앞에서부터 자른다.
     * 다음 커서와 hasNext는 태그 기준으로 정한다. 그래서 글이 지워져 태그만 남은 GeekNews 글을 빼도 다음 페이지는 맞게 이어진다.
     */
    private CursorResponse<TechFeedArticleResponse> findKeywordArticles(
            Long keywordId, TechFeedArticleCursor cursor, int size) {
        // 다음 페이지가 있는지 알려고 출처마다 하나 더 읽는다
        Limit limit = Limit.of(size + 1);
        Map<Long, HnItem> hnItemsById = hnItemRepository
                .findKeywordItems(keywordId, cursor.date(), cursor.idBoundFor(TechFeedSource.HACKER_NEWS), limit)
                .stream()
                .collect(Collectors.toMap(HnItem::getId, Function.identity()));
        List<GeekNewsTag> geekNewsTags = geekNewsTagRepository.findKeywordTags(
                keywordId, cursor.date(), cursor.idBoundFor(TechFeedSource.GEEKNEWS), limit);

        List<TechFeedArticleCursor> positions = Stream.concat(
                        hnItemsById.values().stream().map(TechFeedArticleCursor::from),
                        geekNewsTags.stream().map(TechFeedArticleCursor::from))
                .sorted(TechFeedArticleCursor.LATEST_FIRST)
                .limit(size + 1)
                .toList();
        boolean hasNext = positions.size() > size;
        List<TechFeedArticleCursor> page = hasNext ? positions.subList(0, size) : positions;
        String nextCursor = hasNext ? page.getLast().encode() : null;

        Map<Long, ArticleContent> geekNewsById = findGeekNewsContents(page);
        List<TechFeedArticleResponse> articles = page.stream()
                .map(position -> toArticleResponse(position, hnItemsById, geekNewsById))
                .flatMap(Optional::stream)
                .toList();
        return CursorResponse.of(articles, nextCursor, hasNext);
    }

    // GeekNews 글은 collect 도메인 데이터라 그 도메인 Service로 읽는다
    private Map<Long, ArticleContent> findGeekNewsContents(List<TechFeedArticleCursor> page) {
        List<Long> articleIds = page.stream()
                .filter(position -> position.source() == TechFeedSource.GEEKNEWS)
                .map(TechFeedArticleCursor::id)
                .toList();
        return articleService.findArticleContents(articleIds).stream()
                .collect(Collectors.toMap(ArticleContent::id, Function.identity()));
    }

    // 글이 지워져 태그만 남은 GeekNews 글은 빈 값이 되어 빠진다
    private Optional<TechFeedArticleResponse> toArticleResponse(
            TechFeedArticleCursor position, Map<Long, HnItem> hnItemsById, Map<Long, ArticleContent> geekNewsById) {
        return switch (position.source()) {
            case HACKER_NEWS -> Optional.of(hnItemMapper.toArticleResponse(hnItemsById.get(position.id())));
            case GEEKNEWS ->
                Optional.ofNullable(geekNewsById.get(position.id())).map(geekNewsMapper::toArticleResponse);
        };
    }

    // 키워드 파일에서 빠진 키워드는 보이지 않는다
    private List<SubscriptionItem> findSubscribedKeywords(Long memberId) {
        Map<Long, String> wordsById = keywordFileItems().stream()
                .collect(Collectors.toMap(KeywordItem::keywordId, KeywordItem::word, (first, second) -> first));
        return findSubscriptions(memberId).stream()
                .map(TechFeedSubscription::getKeywordId)
                .filter(wordsById::containsKey)
                .map(keywordId -> new SubscriptionItem(keywordId, wordsById.get(keywordId)))
                .toList();
    }

    // 키워드는 keyword 도메인 데이터라 그 도메인 Service가 메모리에 올려 둔 키워드 파일에서 찾는다
    private KeywordItem findKeyword(String word) {
        String normalized = Keyword.normalize(word);
        return keywordFileItems().stream()
                .filter(item -> Keyword.normalize(item.word()).equals(normalized))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION));
    }

    private List<KeywordItem> keywordFileItems() {
        return keywordService.getKeywordFile().stream()
                .flatMap(file -> file.keywords().stream())
                .toList();
    }

    private List<TechFeedSubscription> findSubscriptions(Long memberId) {
        return techFeedSubscriptionRepository.findAllByMemberIdOrderByIdAsc(memberId);
    }
}
