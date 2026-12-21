package grep.teum.domain.keyword.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.keyword.dto.SubscribeResult;
import grep.teum.domain.keyword.entity.Keyword;
import grep.teum.domain.keyword.entity.SubscriptionCount;
import grep.teum.domain.keyword.repository.KeywordRepository;
import grep.teum.domain.keyword.repository.SubscriptionCountRepository;
import grep.teum.domain.keyword.repository.SubscriptionRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// 동시 요청은 스레드마다 다른 커넥션에서 커밋하므로 @Transactional 롤백 대신 직접 지운다
@SpringBootTest
class SubscriptionServiceTest {

    private static final Long MEMBER_ID = 990_001L;
    private static final Long OTHER_MEMBER_ID = 990_002L;
    private static final List<Long> TEST_MEMBER_IDS = List.of(MEMBER_ID, OTHER_MEMBER_ID);
    private static final int LIMIT = 10;
    private static final int TIMEOUT_SECONDS = 10;
    private static final int RACE_REPETITIONS = 20;

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private SubscriptionCountRepository subscriptionCountRepository;

    @Autowired
    private KeywordRepository keywordRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private List<Keyword> keywords;

    @BeforeEach
    void setUp() {
        deleteTestRows();
        keywords = keywordRepository.findAll().stream()
                .sorted(Comparator.comparing(Keyword::getId))
                .toList();
    }

    @AfterEach
    void tearDown() {
        try {
            assertThat(subscribedCount()).isEqualTo(subscriptionRows());
        } finally {
            deleteTestRows();
        }
    }

    @Test
    void 목록에_있는_단어를_구독하면_새로_만들고_구독_수가_1() {
        SubscribeResult result = subscriptionService.subscribe(MEMBER_ID, "클로드");

        assertThat(result.created()).isTrue();
        assertThat(result.word()).isEqualTo("클로드");
        assertThat(subscriptionRows()).isEqualTo(1);
        assertThat(subscribedCount()).isEqualTo(1);
    }

    @Test
    void 별칭으로_구독하면_대표_키워드로_구독된다() {
        SubscribeResult result = subscriptionService.subscribe(MEMBER_ID, "Anthropic");

        assertThat(result.keywordId()).isEqualTo(keywordIdOf("앤트로픽"));
        assertThat(result.word()).isEqualTo("앤트로픽");
    }

    @Test
    void 앞뒤_공백과_대문자가_섞여도_같은_키워드로_구독된다() {
        SubscribeResult result = subscriptionService.subscribe(MEMBER_ID, "  Llm  ");

        assertThat(result.keywordId()).isEqualTo(keywordIdOf("LLM"));
        assertThat(result.word()).isEqualTo("LLM");
    }

    @Test
    void 이미_구독한_단어는_새로_만들지_않고_구독_수도_그대로() {
        subscriptionService.subscribe(MEMBER_ID, "클로드");

        SubscribeResult result = subscriptionService.subscribe(MEMBER_ID, "클로드");

        assertThat(result.created()).isFalse();
        assertThat(subscriptionRows()).isEqualTo(1);
        assertThat(subscribedCount()).isEqualTo(1);
    }

    @Test
    void 열_개인_회원이_이미_구독한_단어를_다시_요청하면_초과가_아니라_이미_구독됨() {
        subscribeFirst(LIMIT);

        SubscribeResult result =
                subscriptionService.subscribe(MEMBER_ID, keywords.get(0).getDisplayWord());

        assertThat(result.created()).isFalse();
        assertThat(subscriptionRows()).isEqualTo(LIMIT);
        assertThat(subscribedCount()).isEqualTo(LIMIT);
    }

    @Test
    void 목록에_없는_단어는_키워드_없음() {
        assertThatThrownBy(() -> subscriptionService.subscribe(MEMBER_ID, "목록에없는단어"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.KEYWORD_NOT_FOUND_EXCEPTION);
        assertThat(subscriptionRows()).isZero();
    }

    @Test
    void 열_개인_회원이_새_단어를_구독하면_초과_예외이고_행과_구독_수는_그대로() {
        subscribeFirst(LIMIT);

        assertThatThrownBy(() -> subscriptionService.subscribe(
                        MEMBER_ID, keywords.get(LIMIT).getDisplayWord()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION);
        assertThat(subscriptionRows()).isEqualTo(LIMIT);
        assertThat(subscribedCount()).isEqualTo(LIMIT);
    }

    @Test
    void 구독한_키워드를_해제하면_행이_지워지고_구독_수가_줄어든다() {
        SubscribeResult result = subscriptionService.subscribe(MEMBER_ID, "클로드");
        subscriptionService.subscribe(MEMBER_ID, "LLM");

        subscriptionService.unsubscribe(MEMBER_ID, result.keywordId());

        assertThat(subscriptionRepository.existsByMemberIdAndKeywordId(MEMBER_ID, result.keywordId()))
                .isFalse();
        assertThat(subscriptionRows()).isEqualTo(1);
        assertThat(subscribedCount()).isEqualTo(1);
    }

    @Test
    void 구독하지_않은_키워드를_해제해도_예외_없이_구독_수는_그대로() {
        subscriptionService.subscribe(MEMBER_ID, "클로드");

        subscriptionService.unsubscribe(MEMBER_ID, keywordIdOf("LLM"));

        assertThat(subscriptionRows()).isEqualTo(1);
        assertThat(subscribedCount()).isEqualTo(1);
    }

    @Test
    void 같은_키워드를_두_번_해제하면_구독_수는_한_번만_줄어든다() {
        SubscribeResult result = subscriptionService.subscribe(MEMBER_ID, "클로드");
        subscriptionService.subscribe(MEMBER_ID, "LLM");

        subscriptionService.unsubscribe(MEMBER_ID, result.keywordId());
        subscriptionService.unsubscribe(MEMBER_ID, result.keywordId());

        assertThat(subscriptionRows()).isEqualTo(1);
        assertThat(subscribedCount()).isEqualTo(1);
    }

    @Test
    void 아홉_개인_회원이_다른_단어_다섯_개를_동시에_구독하면_하나만_성공한다() throws Exception {
        subscribeFirst(LIMIT - 1);
        List<String> words = keywords.subList(LIMIT - 1, LIMIT + 4).stream()
                .map(Keyword::getDisplayWord)
                .toList();

        List<Object> outcomes = subscribeConcurrently(words);

        assertThat(createdCount(outcomes)).isEqualTo(1);
        assertThat(errorCount(outcomes, ErrorCode.SUBSCRIPTION_LIMIT_EXCEEDED_EXCEPTION))
                .isEqualTo(4);
        assertThat(subscriptionRows()).isEqualTo(LIMIT);
        assertThat(subscribedCount()).isEqualTo(LIMIT);
    }

    @Test
    void 구독_수_행이_없는_회원이_다른_단어_두_개를_동시에_구독하면_둘_다_성공한다() throws Exception {
        assertThat(subscriptionCountRepository.findById(MEMBER_ID)).isEmpty();
        List<String> words =
                List.of(keywords.get(0).getDisplayWord(), keywords.get(1).getDisplayWord());

        List<Object> outcomes = subscribeConcurrently(words);

        assertThat(createdCount(outcomes)).isEqualTo(2);
        assertThat(subscriptionRows()).isEqualTo(2);
        assertThat(subscribedCount()).isEqualTo(2);
    }

    @Test
    void 같은_단어를_동시에_여러_번_구독하면_하나만_만들고_예외가_없다() throws Exception {
        List<String> words = Collections.nCopies(5, "클로드");

        List<Object> outcomes = subscribeConcurrently(words);

        assertThat(outcomes).allSatisfy(outcome -> assertThat(outcome).isInstanceOf(SubscribeResult.class));
        assertThat(createdCount(outcomes)).isEqualTo(1);
        assertThat(subscriptionRows()).isEqualTo(1);
        assertThat(subscribedCount()).isEqualTo(1);
    }

    @RepeatedTest(value = RACE_REPETITIONS, name = "{displayName} {currentRepetition}/{totalRepetitions}")
    void 아홉_개인_회원이_같은_단어를_동시에_두_번_구독하면_하나는_새로_만들고_하나는_이미_구독됨() throws Exception {
        subscribeFirst(LIMIT - 1);
        String word = keywords.get(LIMIT - 1).getDisplayWord();

        List<Object> outcomes = subscribeConcurrently(List.of(word, word));

        assertThat(outcomes.stream().map(this::describe).toList())
                .containsExactlyInAnyOrder("created=true", "created=false");
        assertThat(subscriptionRows()).isEqualTo(LIMIT);
        assertThat(subscribedCount()).isEqualTo(LIMIT);
    }

    @Test
    void 구독한_키워드_id는_그_회원의_것만_구독한_순서대로_나온다() {
        subscriptionService.subscribe(MEMBER_ID, keywords.get(1).getDisplayWord());
        subscriptionService.subscribe(OTHER_MEMBER_ID, keywords.get(2).getDisplayWord());
        subscriptionService.subscribe(MEMBER_ID, keywords.get(0).getDisplayWord());

        assertThat(subscriptionService.findSubscribedKeywordIds(MEMBER_ID))
                .containsExactly(keywords.get(1).getId(), keywords.get(0).getId());
        assertThat(subscriptionService.findSubscribedKeywordIds(OTHER_MEMBER_ID))
                .containsExactly(keywords.get(2).getId());
    }

    @Test
    void 구독이_없으면_구독한_키워드_id는_빈_목록이다() {
        assertThat(subscriptionService.findSubscribedKeywordIds(MEMBER_ID)).isEmpty();
    }

    private List<Object> subscribeConcurrently(List<String> words) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(words.size());
        CountDownLatch ready = new CountDownLatch(words.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (String word : words) {
                futures.add(executor.submit((Callable<Object>) () -> {
                    ready.countDown();
                    start.await();
                    try {
                        return subscriptionService.subscribe(MEMBER_ID, word);
                    } catch (RuntimeException e) {
                        return e;
                    }
                }));
            }
            ready.await();
            start.countDown();

            List<Object> outcomes = new ArrayList<>();
            for (Future<Object> future : futures) {
                outcomes.add(future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            }
            assertThat(outcomes)
                    .allMatch(outcome -> outcome instanceof SubscribeResult || outcome instanceof BusinessException);
            return outcomes;
        } finally {
            executor.shutdownNow();
        }
    }

    private String describe(Object outcome) {
        if (outcome instanceof BusinessException e) {
            return e.getErrorCode().name();
        }
        return "created=" + ((SubscribeResult) outcome).created();
    }

    private long createdCount(List<Object> outcomes) {
        return outcomes.stream()
                .filter(outcome -> outcome instanceof SubscribeResult result && result.created())
                .count();
    }

    private long errorCount(List<Object> outcomes, ErrorCode errorCode) {
        return outcomes.stream()
                .filter(outcome -> outcome instanceof BusinessException e && e.getErrorCode() == errorCode)
                .count();
    }

    private void subscribeFirst(int count) {
        keywords.subList(0, count)
                .forEach(keyword -> subscriptionService.subscribe(MEMBER_ID, keyword.getDisplayWord()));
    }

    private Long keywordIdOf(String displayWord) {
        return keywords.stream()
                .filter(keyword -> keyword.getDisplayWord().equals(displayWord))
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private int subscriptionRows() {
        return subscriptionRepository.findAllByMemberIdOrderByIdAsc(MEMBER_ID).size();
    }

    private int subscribedCount() {
        return subscriptionCountRepository
                .findById(MEMBER_ID)
                .map(SubscriptionCount::getSubscribedCount)
                .orElse(0);
    }

    private void deleteTestRows() {
        TEST_MEMBER_IDS.forEach(memberId -> {
            jdbcTemplate.update("delete from subscription where member_id = ?", memberId);
            jdbcTemplate.update("delete from subscription_count where member_id = ?", memberId);
        });
    }
}
