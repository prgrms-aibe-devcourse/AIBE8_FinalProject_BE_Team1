package com.readme.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.readme.domain.collect.api.ApiCollectContext;
import com.readme.domain.collect.dto.CollectResult;
import com.readme.domain.job.dto.CollectedHnJobPosting;
import com.readme.domain.job.entity.HnJobPosting;
import com.readme.domain.job.repository.HnJobPostingRepository;
import com.readme.domain.news.service.newsdata.NewsDataClient;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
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
class HackerNewsJobCollectorTest {

    private static final String BASE_URL = "https://hn.test/v0";
    private static final long POSTED_AT_UNIX = 1765152000L; // 2025-12-08 00:00 UTC
    private static final LocalDateTime POSTED_AT_SEOUL = LocalDateTime.of(2025, 12, 8, 9, 0);

    @MockitoBean
    private NewsDataClient newsDataClient;

    @Autowired
    private HackerNewsJobCollector hackerNewsJobCollector;

    @Autowired
    private HnJobPostingService hnJobPostingService;

    @Autowired
    private HnJobPostingRepository hnJobPostingRepository;

    @Autowired
    private MockRestServiceServer server;

    @Autowired
    private StringRedisTemplate redisTemplate;

    // 다른 데이터와 겹치지 않게 큰 임의 값을 출처 id로 쓴다
    private final long sourceId = ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);

    // 삭제가 테이블 전체를 보므로 다른 데이터가 섞이지 않게 비우고 시작한다 (테스트 트랜잭션이 끝나면 되돌아간다)
    @BeforeEach
    void clear() {
        hnJobPostingRepository.deleteAllInBatch();
    }

    @AfterEach
    void deleteQuotaKeys() {
        redisTemplate.delete("quota:" + sourceId + ":" + LocalDate.now(ZoneId.of("Asia/Seoul")));
        redisTemplate.delete("quota:" + sourceId + ":rate");
    }

    @Test
    void 새_채용_글을_저장하고_이미_저장한_글은_상세를_부르지_않는다() {
        save(800001L);
        expectJobStoryIds(800001L, 800002L);
        expectItem(job(800002L));

        CollectResult result = hackerNewsJobCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(1, 1, 0));
        HnJobPosting saved = getPosting(800002L);
        assertThat(saved.getTitle()).isEqualTo("채용 800002");
        assertThat(saved.getLink()).isEqualTo("https://example.com/jobs/800002");
        assertThat(saved.getPostedAt()).isEqualTo(POSTED_AT_SEOUL);
    }

    @Test
    void 저장하지_않을_글은_건너뛴다() {
        expectJobStoryIds(800101L, 800102L, 800103L, 800104L, 800105L);
        expectItem("{\"id\":800101,\"type\":\"story\",\"title\":\"일반 글\",\"time\":" + POSTED_AT_UNIX + "}");
        expectItem("{\"id\":800102,\"type\":\"job\",\"deleted\":true,\"time\":" + POSTED_AT_UNIX + "}");
        expectItem("{\"id\":800103,\"type\":\"job\",\"title\":\"죽은 글\",\"dead\":true,\"time\":" + POSTED_AT_UNIX + "}");
        server.expect(requestTo(BASE_URL + "/item/800104.json"))
                .andRespond(withSuccess("null", MediaType.APPLICATION_JSON));
        expectItem("{\"id\":800105,\"type\":\"job\",\"title\":\"본문만 있는 채용\",\"text\":\"설명\",\"time\":" + POSTED_AT_UNIX
                + "}");

        CollectResult result = hackerNewsJobCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(1, 0, 4));
        assertThat(getPosting(800105L).getLink()).isEqualTo("https://news.ycombinator.com/item?id=800105");
    }

    @Test
    void 글_하나의_상세_요청이_실패해도_그_글만_건너뛴다() {
        expectJobStoryIds(800201L, 800202L);
        server.expect(requestTo(BASE_URL + "/item/800201.json")).andRespond(withServerError());
        expectItem(job(800202L));

        CollectResult result = hackerNewsJobCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(1, 0, 1));
        assertThat(hnJobPostingRepository.findAllByHnIdIn(List.of(800201L))).isEmpty();
    }

    @Test
    void 번호_목록에서_빠진_글을_지운다() {
        save(800301L);
        save(800302L);
        expectJobStoryIds(800301L);

        CollectResult result = hackerNewsJobCollector.collect(context(null));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(0, 1, 0));
        assertThat(hnJobPostingRepository.findAllByHnIdIn(List.of(800301L, 800302L)))
                .extracting(HnJobPosting::getHnId)
                .containsExactly(800301L);
    }

    @Test
    void 한도에_걸리면_받은_만큼_저장하고_지우지_않는다() {
        save(800401L);
        expectJobStoryIds(800402L, 800403L);
        expectItem(job(800402L));

        // 하루 한도 2: 번호 목록 1번 + 글 1번까지만 허락된다
        CollectResult result = hackerNewsJobCollector.collect(context(2));

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(1, 0, 0));
        assertThat(hnJobPostingRepository.findAllByHnIdIn(List.of(800401L, 800402L, 800403L)))
                .extracting(HnJobPosting::getHnId)
                .containsExactlyInAnyOrder(800401L, 800402L);
    }

    @Test
    void 번호_목록_요청이_실패하면_우리_예외로_바꿔_던지고_지우지_않는다() {
        save(800501L);
        server.expect(requestTo(BASE_URL + "/jobstories.json")).andRespond(withServerError());

        assertThatThrownBy(() -> hackerNewsJobCollector.collect(context(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.HN_API_CALL_FAILED_EXCEPTION);
        assertThat(hnJobPostingRepository.findAllByHnIdIn(List.of(800501L))).hasSize(1);
    }

    private ApiCollectContext context(Integer dailyLimit) {
        return new ApiCollectContext(sourceId, 1L, BASE_URL, dailyLimit);
    }

    private void save(long hnId) {
        hnJobPostingService.createPostings(List.of(
                new CollectedHnJobPosting(hnId, "채용 " + hnId, "https://example.com/jobs/" + hnId, POSTED_AT_SEOUL)));
    }

    private void expectJobStoryIds(Long... hnIds) {
        String body = Arrays.stream(hnIds).map(String::valueOf).collect(Collectors.joining(",", "[", "]"));
        server.expect(requestTo(BASE_URL + "/jobstories.json"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void expectItem(String itemJson) {
        String hnId = itemJson.replaceAll(".*\"id\":(\\d+).*", "$1");
        server.expect(requestTo(BASE_URL + "/item/" + hnId + ".json"))
                .andRespond(withSuccess(itemJson, MediaType.APPLICATION_JSON));
    }

    // HN이 실제로 주는 칸(by, score)도 함께 넣어 모르는 칸이 있어도 읽히는지 본다
    private String job(long hnId) {
        return "{\"id\":" + hnId + ",\"type\":\"job\",\"by\":\"company\",\"score\":1,"
                + "\"title\":\"채용 " + hnId + "\",\"url\":\"https://example.com/jobs/" + hnId + "\",\"time\":"
                + POSTED_AT_UNIX + "}";
    }

    private HnJobPosting getPosting(long hnId) {
        return hnJobPostingRepository.findAllByHnIdIn(List.of(hnId)).getFirst();
    }
}
