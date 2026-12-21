package grep.teum.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.dto.TechFeedSubscribeResult;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.entity.HnItemTag;
import grep.teum.domain.techfeed.enums.TechFeedSource;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.domain.techfeed.repository.HnItemTagRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class TechFeedSubscriptionServiceTest {

    private static final Long MEMBER_ID = 990_301L;
    private static final int LIMIT = 10;
    private static final int MAX_ARTICLES = 200;
    private static final LocalDateTime POSTED_AT = LocalDateTime.of(2026, 12, 18, 9, 0);

    @Autowired
    private TechFeedSubscriptionService techFeedSubscriptionService;

    @Autowired
    private KeywordService keywordService;

    @Autowired
    private HnItemRepository hnItemRepository;

    @Autowired
    private HnItemTagRepository hnItemTagRepository;

    private List<KeywordItem> keywords;

    // 로컬 DB에 실제 수집한 글과 태그가 있으면 모아 보기 결과에 섞이므로 지우고 시작한다 (테스트가 끝나면 되돌아간다)
    @BeforeEach
    void setUp() {
        hnItemTagRepository.deleteAllInBatch();
        hnItemRepository.deleteAllInBatch();
        keywords = keywordService.getKeywordFile().stream()
                .flatMap(file -> file.keywords().stream())
                .toList();
        assertThat(keywords).hasSizeGreaterThan(LIMIT);
    }

    @Test
    void 새로_구독하면_created가_true_이미_구독했으면_false다() {
        KeywordItem keyword = keywords.getFirst();

        TechFeedSubscribeResult first = techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());
        TechFeedSubscribeResult second = techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());

        assertThat(first.created()).isTrue();
        assertThat(first.keywordId()).isEqualTo(keyword.keywordId());
        assertThat(second.created()).isFalse();
        assertThat(techFeedSubscriptionService.getMySubscriptions(MEMBER_ID).subscriptions())
                .hasSize(1);
    }

    @Test
    void 단어_앞뒤_공백은_무시하고_찾는다() {
        KeywordItem keyword = keywords.getFirst();

        TechFeedSubscribeResult result = techFeedSubscriptionService.subscribe(MEMBER_ID, "  " + keyword.word() + " ");

        assertThat(result.keywordId()).isEqualTo(keyword.keywordId());
        assertThat(result.word()).isEqualTo(keyword.word());
    }

    @Test
    void 키워드_파일에_없는_단어는_구독할_수_없다() {
        assertThatThrownBy(() -> techFeedSubscriptionService.subscribe(MEMBER_ID, "없는키워드zz"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 열한번째_구독은_거절하고_이미_구독한_키워드는_10개여도_성공이다() {
        keywords.subList(0, LIMIT).forEach(keyword -> techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word()));

        assertThatThrownBy(() -> techFeedSubscriptionService.subscribe(
                        MEMBER_ID, keywords.get(LIMIT).word()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
        assertThat(techFeedSubscriptionService
                        .subscribe(MEMBER_ID, keywords.getFirst().word())
                        .created())
                .isFalse();
    }

    @Test
    void 목록은_구독한_순서대로_한도와_함께_준다() {
        techFeedSubscriptionService.subscribe(MEMBER_ID, keywords.get(2).word());
        techFeedSubscriptionService.subscribe(MEMBER_ID, keywords.get(0).word());

        var response = techFeedSubscriptionService.getMySubscriptions(MEMBER_ID);

        assertThat(response.limit()).isEqualTo(LIMIT);
        assertThat(response.subscriptions())
                .extracting(SubscriptionItem::keywordId)
                .containsExactly(keywords.get(2).keywordId(), keywords.get(0).keywordId());
    }

    @Test
    void 해제하면_목록에서_빠지고_구독하지_않은_키워드를_해제해도_예외가_없다() {
        KeywordItem keyword = keywords.getFirst();
        techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());

        techFeedSubscriptionService.unsubscribe(MEMBER_ID, keyword.keywordId());
        techFeedSubscriptionService.unsubscribe(MEMBER_ID, keyword.keywordId());

        assertThat(techFeedSubscriptionService.getMySubscriptions(MEMBER_ID).subscriptions())
                .isEmpty();
    }

    @Test
    void 모아_보기는_구독_키워드가_붙은_글만_최신순으로_한_번씩_준다() {
        KeywordItem first = keywords.get(0);
        KeywordItem second = keywords.get(1);
        KeywordItem notSubscribed = keywords.get(2);
        HnItem both = saveItem(7_100_001L, POSTED_AT, first, second);
        HnItem older = saveItem(7_100_002L, POSTED_AT.minusHours(1), first);
        saveItem(7_100_003L, POSTED_AT.plusHours(1), notSubscribed);
        saveItem(7_100_004L, POSTED_AT.plusHours(2));
        techFeedSubscriptionService.subscribe(MEMBER_ID, first.word());
        techFeedSubscriptionService.subscribe(MEMBER_ID, second.word());

        List<TechFeedArticleResponse> articles = techFeedSubscriptionService.getSubscribedArticles(MEMBER_ID);

        assertThat(articles)
                .extracting(TechFeedArticleResponse::title)
                .containsExactly(both.getTitle(), older.getTitle());
        assertThat(articles).extracting(TechFeedArticleResponse::source).containsOnly(TechFeedSource.HACKER_NEWS);
        assertThat(articles.getFirst().discussionLink()).isEqualTo(both.getDiscussionLink());
    }

    @Test
    void 모아_보기는_최신_200개까지만_주고_작성_시각이_같으면_id가_큰_글이_먼저다() {
        KeywordItem keyword = keywords.getFirst();
        // 작성 시각이 같은 글 10개를 맨 앞에 두어 같은 시각의 순서도 본다
        for (int i = 0; i < MAX_ARTICLES + 5; i++) {
            LocalDateTime postedAt = i < 10 ? POSTED_AT : POSTED_AT.minusMinutes(i);
            saveItem(7_200_000L + i, postedAt, keyword);
        }
        List<String> expected = hnItemRepository.findAll().stream()
                .sorted(Comparator.comparing(HnItem::getPostedAt)
                        .thenComparing(HnItem::getId)
                        .reversed())
                .limit(MAX_ARTICLES)
                .map(HnItem::getTitle)
                .toList();
        techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());

        List<TechFeedArticleResponse> articles = techFeedSubscriptionService.getSubscribedArticles(MEMBER_ID);

        assertThat(articles).extracting(TechFeedArticleResponse::title).containsExactlyElementsOf(expected);
    }

    @Test
    void 구독이_없으면_빈_목록이다() {
        saveItem(7_100_005L, POSTED_AT, keywords.getFirst());

        assertThat(techFeedSubscriptionService.getSubscribedArticles(MEMBER_ID)).isEmpty();
    }

    private HnItem saveItem(Long hnId, LocalDateTime postedAt, KeywordItem... tags) {
        HnItem item = hnItemRepository.save(new HnItem(hnId, "title " + hnId, null, postedAt, null));
        for (KeywordItem tag : tags) {
            hnItemTagRepository.save(new HnItemTag(item, tag.keywordId()));
        }
        return item;
    }
}
