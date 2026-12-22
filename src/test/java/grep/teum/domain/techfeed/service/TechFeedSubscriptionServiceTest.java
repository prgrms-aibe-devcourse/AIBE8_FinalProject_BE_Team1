package grep.teum.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.dto.TechFeedSubscribeResult;
import grep.teum.domain.techfeed.dto.response.MyTechFeedSubscriptionsResponse.SubscriptionItem;
import grep.teum.domain.techfeed.dto.response.TechFeedArticleResponse;
import grep.teum.domain.techfeed.dto.response.TechFeedSubscribedBlockResponse;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.entity.HnItemTag;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.domain.techfeed.repository.HnItemTagRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
    private static final int BLOCK_SIZE = 5;
    private static final int PAGE_SIZE = 20;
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

    // 로컬 DB에 실제 수집한 글과 태그가 있으면 블록 · 글 목록 결과에 섞이므로 지우고 시작한다 (테스트가 끝나면 되돌아간다)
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
    void 블록은_구독한_순서대로_키워드마다_전체_글_수와_최신_5개를_준다() {
        KeywordItem many = keywords.get(0);
        KeywordItem few = keywords.get(1);
        KeywordItem notSubscribed = keywords.get(2);
        for (int i = 0; i < BLOCK_SIZE + 2; i++) {
            saveItem(7_100_000L + i, POSTED_AT.minusHours(i), many);
        }
        HnItem both = saveItem(7_100_100L, POSTED_AT.plusHours(1), many, few);
        saveItem(7_100_101L, POSTED_AT.plusHours(2), notSubscribed);
        techFeedSubscriptionService.subscribe(MEMBER_ID, few.word());
        techFeedSubscriptionService.subscribe(MEMBER_ID, many.word());

        List<TechFeedSubscribedBlockResponse> blocks = techFeedSubscriptionService.getSubscribedBlocks(MEMBER_ID);

        assertThat(blocks)
                .extracting(TechFeedSubscribedBlockResponse::keywordId)
                .containsExactly(few.keywordId(), many.keywordId());
        assertThat(blocks.get(0).totalCount()).isEqualTo(1);
        assertThat(blocks.get(1).totalCount()).isEqualTo(BLOCK_SIZE + 3);
        assertThat(blocks.get(1).articles())
                .extracting(TechFeedArticleResponse::title)
                .containsExactly(both.getTitle(), "title 7100000", "title 7100001", "title 7100002", "title 7100003");
        TechFeedArticleResponse article = blocks.get(0).articles().getFirst();
        assertThat(article.source()).isEqualTo("Hacker News");
        assertThat(article.id()).isEqualTo(both.getId());
        assertThat(article.content()).isNull();
        assertThat(article.discussionLink()).isEqualTo(both.getDiscussionLink());
        assertThat(article.date()).isEqualTo(both.getPostedAt());
    }

    @Test
    void 구독이_없으면_블록도_없다() {
        saveItem(7_100_200L, POSTED_AT, keywords.getFirst());

        assertThat(techFeedSubscriptionService.getSubscribedBlocks(MEMBER_ID)).isEmpty();
    }

    @Test
    void 키워드_글은_20개씩_커서로_이어지고_작성_시각이_같은_글도_빠지거나_겹치지_않는다() {
        KeywordItem keyword = keywords.getFirst();
        // 작성 시각이 같은 글 25개가 첫 페이지 경계(20번째)에 걸치게 한다
        for (int i = 0; i < 45; i++) {
            LocalDateTime postedAt = i < 25 ? POSTED_AT : POSTED_AT.minusMinutes(i);
            saveItem(7_200_000L + i, postedAt, keyword);
        }
        saveItem(7_200_100L, POSTED_AT.plusHours(1), keywords.get(1));
        List<Long> expected = hnItemRepository.findAll().stream()
                .filter(item -> item.getHnId() < 7_200_100L)
                .sorted(Comparator.comparing(HnItem::getPostedAt)
                        .thenComparing(HnItem::getId)
                        .reversed())
                .map(HnItem::getId)
                .toList();
        techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());

        List<Long> actual = new ArrayList<>();
        List<Integer> pageSizes = new ArrayList<>();
        String cursor = null;
        CursorResponse<TechFeedArticleResponse> page;
        do {
            page = techFeedSubscriptionService.getKeywordArticles(MEMBER_ID, keyword.keywordId(), cursor);
            page.items().forEach(article -> actual.add(article.id()));
            pageSizes.add(page.items().size());
            cursor = page.nextCursor();
        } while (page.hasNext());

        assertThat(pageSizes).containsExactly(PAGE_SIZE, PAGE_SIZE, 5);
        assertThat(actual).containsExactlyElementsOf(expected);
        assertThat(page.nextCursor()).isNull();
    }

    @Test
    void 구독하지_않은_키워드의_글은_볼_수_없다() {
        KeywordItem keyword = keywords.getFirst();
        saveItem(7_100_300L, POSTED_AT, keyword);

        assertThatThrownBy(() -> techFeedSubscriptionService.getKeywordArticles(MEMBER_ID, keyword.keywordId(), null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TECH_FEED_SUBSCRIPTION_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 해석할_수_없는_커서는_거절한다() {
        KeywordItem keyword = keywords.getFirst();
        techFeedSubscriptionService.subscribe(MEMBER_ID, keyword.word());

        assertThatThrownBy(() -> techFeedSubscriptionService.getKeywordArticles(MEMBER_ID, keyword.keywordId(), "!!!"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TECH_FEED_INVALID_CURSOR_EXCEPTION);
    }

    private HnItem saveItem(Long hnId, LocalDateTime postedAt, KeywordItem... tags) {
        HnItem item = hnItemRepository.save(new HnItem(hnId, "title " + hnId, null, postedAt, null));
        for (KeywordItem tag : tags) {
            hnItemTagRepository.save(new HnItemTag(item, tag.keywordId()));
        }
        return item;
    }
}
