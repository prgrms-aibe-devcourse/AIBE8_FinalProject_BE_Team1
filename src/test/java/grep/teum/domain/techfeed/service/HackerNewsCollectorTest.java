package grep.teum.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import grep.teum.domain.collect.api.ApiCollectContext;
import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.community.service.PostImageModerator;
import grep.teum.domain.job.service.GreenhouseClient;
import grep.teum.domain.news.service.newsdata.NewsDataClient;
import grep.teum.domain.techfeed.dto.CollectedHnItem;
import grep.teum.domain.techfeed.dto.HnTopRank;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.AutoConfigureMockRestServiceServer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.annotation.Transactional;

// HN API는 가짜 서버(MockRestServiceServer)로, 호출 한도는 로컬 Redis의 진짜 QuotaGuard로 확인한다.
// 가짜 서버는 적어 둔 순서대로만 응답하고, 적지 않은 호출이 오면 실패한다
@SpringBootTest
@AutoConfigureMockRestServiceServer
@Transactional
class HackerNewsCollectorTest {

    private static final String BASE_URL = "https://hn.test/v0";
    private static final long POSTED_AT_UNIX = 1765152000L; // 2025-12-08 00:00 UTC
    private static final LocalDateTime POSTED_AT_SEOUL = LocalDateTime.of(2025, 12, 8, 9, 0);

    @MockitoBean
    private NewsDataClient newsDataClient;

    @MockitoBean
    private GreenhouseClient greenhouseClient;

    @MockitoBean
    private PostImageModerator postImageModerator;

    @Autowired
    private HackerNewsCollector hackerNewsCollector;

    @Autowired
    private HnItemService hnItemService;

    @Autowired
    private HnItemRepository hnItemRepository;

    @Autowired
    private MockRestServiceServer server;

    @Autowired
    private StringRedisTemplate redisTemplate;

    // 다른 데이터와 겹치지 않게 큰 임의 값을 출처 id로 쓴다
    private final long sourceId = ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);

    @BeforeEach
    void clearTopRanks() {
        hnItemRepository.updateAllTopRanksToNull(LocalDateTime.now());
    }

    @AfterEach
    void deleteQuotaKeys() {
        redisTemplate.delete("quota:" + sourceId + ":" + LocalDate.now(ZoneId.of("Asia/Seoul")));
        redisTemplate.delete("quota:" + sourceId + ":rate");
    }

    @Test
    void 인기글과_최신글을_저장하고_두_목록에_모두_있는_글은_한_번만_부른다() {
        expectStoryIds("topstories", 600001L, 600002L);
        expectItem(story(600001L));
        expectItem(story(600002L));
        expectStoryIds("newstories", 600003L, 600001L);
        expectItem(story(600003L));

        CollectResult result = hackerNewsCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(3, 1, 0));
        assertThat(getItem(600001L).getTopRank()).isEqualTo(1);
        assertThat(getItem(600002L).getTopRank()).isEqualTo(2);
        assertThat(getItem(600003L).getTopRank()).isNull();
        assertThat(getItem(600001L).getTitle()).isEqualTo("글 600001");
        assertThat(getItem(600001L).getLink()).isEqualTo("https://example.com/600001");
        assertThat(getItem(600001L).getPostedAt()).isEqualTo(POSTED_AT_SEOUL);
    }

    @Test
    void 인기글은_30개_최신글은_50개까지만_부른다() {
        Long[] topIds = LongStream.range(600101L, 600133L).boxed().toArray(Long[]::new);
        Long[] newIds = LongStream.range(600201L, 600253L).boxed().toArray(Long[]::new);
        expectStoryIds("topstories", topIds);
        LongStream.range(600101L, 600131L).forEach(hnId -> expectItem(story(hnId)));
        expectStoryIds("newstories", newIds);
        LongStream.range(600201L, 600251L).forEach(hnId -> expectItem(story(hnId)));

        CollectResult result = hackerNewsCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(80, 0, 0));
        assertThat(getItem(600130L).getTopRank()).isEqualTo(30);
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(600131L, 600132L, 600251L, 600252L)))
                .isEmpty();
    }

    @Test
    void 이미_저장한_글은_상세를_부르지_않고_인기_순위만_바꾼다() {
        hnItemService.createItems(List.of(), List.of(collected(600801L)));
        expectStoryIds("topstories", 600802L, 600801L);
        expectItem(story(600802L));
        expectStoryIds("newstories", 600801L, 600803L);
        expectItem(story(600803L));

        CollectResult result = hackerNewsCollector.collect(context(null));

        // 600801의 상세를 적어 두지 않았으므로 불렀다면 가짜 서버가 실패한다
        server.verify();
        assertThat(result).isEqualTo(new CollectResult(2, 2, 0));
        assertThat(getItem(600801L).getTopRank()).isEqualTo(2);
        assertThat(getItem(600802L).getTopRank()).isEqualTo(1);
        assertThat(getItem(600803L).getTopRank()).isNull();
    }

    @Test
    void 저장하지_않을_글은_건너뛴다() {
        expectStoryIds("topstories", 600301L, 600302L, 600303L, 600304L, 600305L, 600306L);
        expectItem(story(600301L));
        expectItem("{\"id\":600302,\"type\":\"job\",\"title\":\"채용\",\"time\":" + POSTED_AT_UNIX + "}");
        expectItem("{\"id\":600303,\"type\":\"story\",\"deleted\":true,\"time\":" + POSTED_AT_UNIX + "}");
        expectItem(
                "{\"id\":600304,\"type\":\"story\",\"title\":\"죽은 글\",\"dead\":true,\"time\":" + POSTED_AT_UNIX + "}");
        server.expect(requestTo(BASE_URL + "/item/600305.json"))
                .andRespond(withSuccess("null", MediaType.APPLICATION_JSON));
        expectItem("{\"id\":600306,\"type\":\"story\",\"title\":\"Ask HN: 질문\",\"time\":" + POSTED_AT_UNIX + "}");
        expectStoryIds("newstories");

        CollectResult result = hackerNewsCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(2, 0, 4));
        assertThat(getItem(600306L).getLink()).isEqualTo("https://news.ycombinator.com/item?id=600306");
        // 건너뛴 2~5번째 자리는 비고, 6번째 글은 당겨지지 않고 6위다
        assertThat(getItem(600301L).getTopRank()).isEqualTo(1);
        assertThat(getItem(600306L).getTopRank()).isEqualTo(6);
    }

    @Test
    void 인기글_3위가_저장하지_않는_글이어도_4위_글은_4위다() {
        expectStoryIds("topstories", 600601L, 600602L, 600603L, 600604L);
        expectItem(story(600601L));
        expectItem(story(600602L));
        expectItem("{\"id\":600603,\"type\":\"story\",\"deleted\":true,\"time\":" + POSTED_AT_UNIX + "}");
        expectItem(story(600604L));
        expectStoryIds("newstories");

        CollectResult result = hackerNewsCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(3, 0, 1));
        assertThat(getItem(600602L).getTopRank()).isEqualTo(2);
        assertThat(getItem(600604L).getTopRank()).isEqualTo(4);
    }

    @Test
    void 글_하나의_상세_요청이_실패해도_그_글만_건너뛰고_나머지는_저장한다() {
        expectStoryIds("topstories", 600701L, 600702L, 600703L);
        expectItem(story(600701L));
        server.expect(requestTo(BASE_URL + "/item/600702.json")).andRespond(withServerError());
        expectItem(story(600703L));
        expectStoryIds("newstories", 600704L);
        expectItem(story(600704L));

        CollectResult result = hackerNewsCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(3, 0, 1));
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(600702L))).isEmpty();
        assertThat(getItem(600703L).getTopRank()).isEqualTo(3);
        assertThat(getItem(600704L).getTopRank()).isNull();
    }

    @Test
    void 인기글_도중_한도에_걸리면_지난_순위를_그대로_두고_멈춘다() {
        hnItemService.createItems(List.of(new HnTopRank(600401L, 1)), List.of(collected(600401L)));
        expectStoryIds("topstories", 600402L, 600403L);
        expectItem(story(600402L));

        // 하루 한도 2: 인기글 목록 1번 + 글 1번까지만 허락된다
        CollectResult result = hackerNewsCollector.collect(context(2));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(0, 0, 1));
        assertThat(getItem(600401L).getTopRank()).isEqualTo(1);
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(600402L, 600403L))).isEmpty();
    }

    @Test
    void 최신글_도중_한도에_걸리면_받은_만큼_저장한다() {
        expectStoryIds("topstories", 600501L);
        expectItem(story(600501L));
        expectStoryIds("newstories", 600502L, 600503L);
        expectItem(story(600502L));

        // 하루 한도 4: 인기글 목록·글 1번, 최신글 목록·글 1번까지만 허락된다
        CollectResult result = hackerNewsCollector.collect(context(4));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(2, 0, 0));
        assertThat(getItem(600501L).getTopRank()).isEqualTo(1);
        assertThat(getItem(600502L).getTopRank()).isNull();
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(600503L))).isEmpty();
    }

    @Test
    void 번호_목록_요청이_실패하면_우리_예외로_바꿔_던진다() {
        server.expect(requestTo(BASE_URL + "/topstories.json")).andRespond(withServerError());

        assertThatThrownBy(() -> hackerNewsCollector.collect(context(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.HN_API_CALL_FAILED_EXCEPTION);
    }

    private ApiCollectContext context(Integer dailyLimit) {
        return new ApiCollectContext(sourceId, 1L, BASE_URL, dailyLimit);
    }

    private void expectStoryIds(String listName, Long... hnIds) {
        String body = Arrays.stream(hnIds).map(String::valueOf).collect(Collectors.joining(",", "[", "]"));
        server.expect(requestTo(BASE_URL + "/" + listName + ".json"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void expectItem(String itemJson) {
        String hnId = itemJson.replaceAll(".*\"id\":(\\d+).*", "$1");
        server.expect(requestTo(BASE_URL + "/item/" + hnId + ".json"))
                .andRespond(withSuccess(itemJson, MediaType.APPLICATION_JSON));
    }

    // HN이 실제로 주는 칸(by, score, kids)도 함께 넣어 모르는 칸이 있어도 읽히는지 본다
    private String story(long hnId) {
        return "{\"id\":" + hnId + ",\"type\":\"story\",\"by\":\"someone\",\"score\":10,\"kids\":[1,2],"
                + "\"title\":\"글 " + hnId + "\",\"url\":\"https://example.com/" + hnId + "\",\"time\":"
                + POSTED_AT_UNIX + "}";
    }

    private CollectedHnItem collected(long hnId) {
        return new CollectedHnItem(hnId, "글 " + hnId, "https://example.com/" + hnId, POSTED_AT_SEOUL);
    }

    private HnItem getItem(long hnId) {
        return hnItemRepository.findAllByHnIdIn(List.of(hnId)).getFirst();
    }
}
