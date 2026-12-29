package grep.teum.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import grep.teum.domain.collect.api.ApiCollectContext;
import grep.teum.domain.collect.api.QuotaGuard;
import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.community.service.PostImageModerator;
import grep.teum.domain.job.entity.JobPosting;
import grep.teum.domain.job.enums.ExperienceLevel;
import grep.teum.domain.job.enums.JobCategory;
import grep.teum.domain.job.enums.JobRegion;
import grep.teum.domain.job.enums.JobStack;
import grep.teum.domain.job.mapper.GreenhouseJobMapper;
import grep.teum.domain.job.repository.JobPostingRepository;
import grep.teum.domain.news.service.newsdata.NewsDataClient;
import grep.teum.domain.techfeed.service.HackerNewsClient;
import grep.teum.global.exception.BusinessException;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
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

// Greenhouse는 실제 응답 모양을 따른 가짜 서버로, 호출 한도는 로컬 Redis의 진짜 QuotaGuard로 확인한다
@SpringBootTest
@AutoConfigureMockRestServiceServer
@Transactional
class GreenhouseJobCollectorTest {

    private static final String BASE_URL = "https://greenhouse.test/v1/boards";
    private static final String NO_JOBS = "{\"jobs\": [], \"meta\": {\"total\": 0}}";

    @MockitoBean
    private NewsDataClient newsDataClient;

    @MockitoBean
    private HackerNewsClient hackerNewsClient;

    @MockitoBean
    private PostImageModerator postImageModerator;

    @Autowired
    private GreenhouseClient greenhouseClient;

    @Autowired
    private GreenhouseJobMapper greenhouseJobMapper;

    @Autowired
    private QuotaGuard quotaGuard;

    @Autowired
    private JobPostingService jobPostingService;

    @Autowired
    private GreenhouseProperties configuredProperties;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private MockRestServiceServer server;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private EntityManager entityManager;

    private final long sourceId = ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);
    private GreenhouseJobCollector collector;

    // 회사 목록이 바뀌어도 테스트가 깨지지 않게 두 회사만 쓴다
    @BeforeEach
    void setUp() {
        collector = collectorOf(Map.of("daangn", "당근", "coupang", "쿠팡"));
    }

    @AfterEach
    void deleteQuotaKeys() {
        redisTemplate.delete("quota:" + sourceId + ":" + LocalDate.now(ZoneId.of("Asia/Seoul")));
    }

    @Test
    void 설정의_회사_목록을_읽는다() {
        assertThat(configuredProperties.companies()).containsEntry("daangn", "당근");
    }

    @Test
    void 공고의_직무_지역_기술스택을_정리해_저장한다() {
        respond("daangn", job(1, "Software Engineer, Backend - 광고", "Pangyo; Seoul, South Korea; Tokyo, Japan"));
        respond("coupang", job(2, "Account Executive", "Remote, South Korea"));

        CollectResult result = collect(null);

        server.verify();
        assertThat(result).isEqualTo(new CollectResult(2, 0, 0));
        JobPosting backend = getPosting("1");
        assertThat(backend.getCompanyName()).isEqualTo("당근");
        assertThat(backend.getTitle()).isEqualTo("Software Engineer, Backend - 광고");
        assertThat(backend.getUrl()).isEqualTo("https://example.com/jobs/1");
        assertThat(backend.getDeadline()).isNull();
        assertThat(backend.getExperienceLevel()).isEqualTo(ExperienceLevel.ANY);
        assertThat(backend.getCategoryValues()).containsExactly(JobCategory.BACKEND);
        assertThat(backend.getRegionValues()).containsExactlyInAnyOrder(JobRegion.SEOUL, JobRegion.GYEONGGI);
        assertThat(backend.getStackValues()).containsExactlyInAnyOrder(JobStack.KOTLIN, JobStack.SPRING);
        JobPosting sales = getPosting("2");
        assertThat(sales.getRegionValues()).containsExactly(JobRegion.REMOTE);
        assertThat(sales.getStackValues()).isEmpty();
    }

    @Test
    void 해외_공고는_세지_않고_직무를_모르는_한국_공고는_건너뛴_수로_센다() {
        respond("daangn", job(1, "Backend Engineer", "Seoul"), job(2, "Backend Engineer", "Tokyo, Japan"));
        respond("coupang", job(3, "[쿠팡풀필먼트서비스] 물류센터 보건관리자", "South Korea"), job(4, "Backend Engineer", "South Korea"));

        CollectResult result = collect(null);

        assertThat(result).isEqualTo(new CollectResult(2, 0, 1));
        assertThat(findPostings("2", "3")).isEmpty();
        assertThat(getPosting("4").getRegionValues()).containsExactly(JobRegion.ETC);
    }

    @Test
    void 내려간_공고는_지우고_남은_공고는_중복으로_센다() {
        respond("daangn", job(1, "Backend Engineer", "Seoul"), job(2, "iOS Engineer", "Seoul"));
        respond("coupang", job(3, "Backend Engineer", "Seoul"));
        respond("daangn", job(1, "Backend Engineer", "Seoul"));
        respond("coupang", job(3, "Backend Engineer", "Seoul"));

        collect(null);
        CollectResult second = collect(null);

        assertThat(second).isEqualTo(new CollectResult(0, 2, 0));
        assertThat(findPostings("1", "2", "3"))
                .extracting(JobPosting::getExternalId)
                .containsExactlyInAnyOrder("1", "3");
    }

    @Test
    void 요청이_실패하거나_0개를_준_회사의_공고는_지우지_않고_다른_회사는_저장한다() {
        respond("daangn", job(1, "Backend Engineer", "Seoul"));
        respond("coupang", job(2, "Backend Engineer", "Seoul"));
        server.expect(requestTo(url("daangn"))).andRespond(withServerError());
        respond("coupang", job(3, "Backend Engineer", "Seoul"));
        server.expect(requestTo(url("daangn"))).andRespond(withSuccess(NO_JOBS, MediaType.APPLICATION_JSON));
        respond("coupang", job(3, "Backend Engineer", "Seoul"));

        collect(null);
        collect(null);
        collect(null);

        assertThat(findPostings("1", "2", "3"))
                .extracting(JobPosting::getExternalId)
                .containsExactlyInAnyOrder("1", "3");
    }

    @Test
    void 설정에서_뺀_회사의_공고는_지운다() {
        respond("daangn", job(1, "Backend Engineer", "Seoul"));
        respond("coupang", job(2, "Backend Engineer", "Seoul"));
        respond("daangn", job(1, "Backend Engineer", "Seoul"));

        collect(null);
        collector = collectorOf(Map.of("daangn", "당근"));
        collect(null);

        assertThat(findPostings("1", "2")).extracting(JobPosting::getExternalId).containsExactly("1");
    }

    @Test
    void 모든_회사가_실패하면_수집_실패로_올린다() {
        server.expect(requestTo(url("daangn"))).andRespond(withServerError());
        server.expect(requestTo(url("coupang"))).andRespond(withServerError());

        assertThatThrownBy(() -> collect(null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 한도에_걸리면_그때까지_받은_회사만_저장한다() {
        respond("daangn", job(1, "Backend Engineer", "Seoul"));

        CollectResult result = collect(1);

        server.verify();
        assertThat(result.savedCount()).isEqualTo(1);
    }

    private GreenhouseJobCollector collectorOf(Map<String, String> companies) {
        // 가짜 서버는 요청 순서를 지켜야 하므로 당근, 쿠팡 순으로 고정한다
        return new GreenhouseJobCollector(
                greenhouseClient,
                greenhouseJobMapper,
                new GreenhouseProperties(new TreeMap<>(companies).descendingMap()),
                quotaGuard,
                jobPostingService);
    }

    private CollectResult collect(Integer dailyLimit) {
        CollectResult result = collector.collect(new ApiCollectContext(sourceId, 1L, BASE_URL, dailyLimit));
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    private void respond(String board, String... jobs) {
        String body = "{\"jobs\": [%s], \"meta\": {\"total\": %d}}".formatted(String.join(",", jobs), jobs.length);
        server.expect(requestTo(url(board))).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private static String url(String board) {
        return BASE_URL + "/" + board + "/jobs?content=true";
    }

    private static String job(int id, String title, String location) {
        return """
                {
                  "id": %1$d,
                  "title": "%2$s",
                  "absolute_url": "https://example.com/jobs/%1$d",
                  "location": {"name": "%3$s"},
                  "departments": [{"id": 1, "name": "Tech", "child_ids": []}],
                  "content": "&lt;p&gt;Kotlin&amp;nbsp;/ &lt;strong&gt;Spring&lt;/strong&gt; &lt;a href=\\"https://java.example/Java\\"&gt;링크&lt;/a&gt;&lt;/p&gt;",
                  "application_deadline": null,
                  "metadata": []
                }
                """.formatted(id, title, location);
    }

    private JobPosting getPosting(String externalId) {
        return findPostings(externalId).getFirst();
    }

    private List<JobPosting> findPostings(String... externalIds) {
        return jobPostingRepository.findAllBySourceIdAndExternalIdIn(sourceId, List.of(externalIds));
    }
}
