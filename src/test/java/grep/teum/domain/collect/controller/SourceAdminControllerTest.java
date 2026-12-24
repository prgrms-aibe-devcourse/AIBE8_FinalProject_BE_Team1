package grep.teum.domain.collect.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.collect.api.ApiCollectContext;
import grep.teum.domain.collect.api.ApiCollector;
import grep.teum.domain.collect.dto.CollectResult;
import grep.teum.domain.collect.entity.CollectLog;
import grep.teum.domain.collect.entity.Source;
import grep.teum.domain.collect.enums.SourceDomain;
import grep.teum.domain.collect.enums.SourceFormat;
import grep.teum.domain.collect.enums.TriggerType;
import grep.teum.domain.collect.repository.CollectLogRepository;
import grep.teum.domain.collect.repository.SourceRepository;
import grep.teum.global.security.JwtProvider;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SourceAdminControllerTest {

    private static final Long MEMBER_ID = 990_201L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @MockitoSpyBean
    private SourceRepository sourceRepository;

    @Autowired
    private CollectLogRepository collectLogRepository;

    @Test
    void 관리자가_출처를_등록하면_201과_새_출처_id를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = sourceJson("테스트 출처");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isCreated()).andExpect(jsonPath("$.sourceId").isNumber());
    }

    @Test
    void 일반_회원이_출처를_등록하면_403() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
        String body = sourceJson("테스트 출처");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"));
    }

    @Test
    void 출처_이름이_비어_있으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = sourceJson("");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.name").value("출처 이름을 입력해 주세요."));
    }

    @Test
    void 수집_주기가_틀리면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = sourceJson("테스트 출처", "0 * * * *");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.collectCron").value("올바른 수집 주기를 입력해 주세요."));
    }

    @Test
    void RSS_출처에_수집기_키가_있으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("RSS_2_0", ", \"collectorKey\": \"NEWSDATA\"");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.collectorKey").value("RSS와 Atom 출처에는 수집기 키를 넣을 수 없습니다."));
    }

    @Test
    void Atom_출처에_하루_호출_한도가_있으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("ATOM", ", \"dailyLimit\": 100");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.dailyLimit").value("RSS와 Atom 출처에는 하루 호출 한도를 넣을 수 없습니다."));
    }

    @Test
    void API_출처에_요약_길이가_있으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("API", ", \"collectorKey\": \"NEWSDATA\", \"summaryMaxLength\": 150");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.summaryMaxLength").value("API 출처에는 요약 길이를 넣을 수 없습니다."));
    }

    @Test
    void API_출처에_수집기_키가_없으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("API", "");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.collectorKey").value("API 출처에는 수집기 키를 입력해 주세요."));
    }

    @Test
    void API_출처의_수집기_키가_등록되지_않았으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("API", ", \"collectorKey\": \"NOT_EXIST\"");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.collectorKey").value("등록되지 않은 수집기 키입니다."));
    }

    @Test
    void 틀린_칸이_둘이면_둘_다_알려_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("RSS_2_0", ", \"collectorKey\": \"NEWSDATA\", \"dailyLimit\": 100");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.collectorKey").exists())
                .andExpect(jsonPath("$.errors.dailyLimit").exists());
    }

    @Test
    void 등록된_키로_API_출처를_등록하면_201과_새_출처_id를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("API", ", \"collectorKey\": \"" + FakeApiCollector.KEY + "\", \"dailyLimit\": 200");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isCreated()).andExpect(jsonPath("$.sourceId").isNumber());
    }

    @Test
    void 같은_URL을_다시_등록하면_409와_중복_오류를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String url = "https://news.example.com/" + UUID.randomUUID() + "/rss";
        createSource(accessToken, urlJson(url)).andExpect(status().isCreated());

        // when
        ResultActions result = createSource(accessToken, urlJson(url));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOURCE_URL_DUPLICATED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("이미 등록된 출처 URL입니다."));
    }

    @Test
    void 사전_확인을_통과해도_DB_유니크_키가_막으면_같은_409를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String url = "https://news.example.com/" + UUID.randomUUID() + "/rss";
        createSource(accessToken, urlJson(url)).andExpect(status().isCreated());
        doReturn(false).when(sourceRepository).existsByUrl(url);

        // when
        ResultActions result = createSource(accessToken, urlJson(url));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOURCE_URL_DUPLICATED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("이미 등록된 출처 URL입니다."));
    }

    @Test
    void 요약_길이가_0이면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("RSS_2_0", ", \"summaryMaxLength\": 0");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.summaryMaxLength").value("요약 길이는 1 이상으로 입력해 주세요."));
    }

    @Test
    void 요약_길이가_음수면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("RSS_2_0", ", \"summaryMaxLength\": -3");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.summaryMaxLength").value("요약 길이는 1 이상으로 입력해 주세요."));
    }

    @Test
    void 하루_호출_한도가_음수면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = formatJson("API", ", \"collectorKey\": \"NEWSDATA\", \"dailyLimit\": -5");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.dailyLimit").value("하루 호출 한도는 0 이상으로 입력해 주세요."));
    }

    @Test
    void URL_끝에_공백만_다르면_409를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String url = "https://news.example.com/" + UUID.randomUUID() + "/rss";
        createSource(accessToken, urlJson(url)).andExpect(status().isCreated());

        // when
        ResultActions result = createSource(accessToken, urlJson(url + " "));

        // then
        result.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SOURCE_URL_DUPLICATED_EXCEPTION"));
    }

    @Test
    void 같은_수집기_키로_URL만_다른_API_출처를_등록하면_409와_중복_오류를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String extraFields = ", \"collectorKey\": \"" + FakeApiCollector.KEY + "\"";
        createSource(accessToken, formatJson("API", extraFields)).andExpect(status().isCreated());

        // when
        ResultActions result = createSource(accessToken, formatJson("API", extraFields));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("이미 등록된 수집기 키입니다."));
    }

    @Test
    void 수집기_키가_없는_RSS_출처는_URL이_다르면_여러_개_등록된다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        createSource(accessToken, formatJson("RSS_2_0", "")).andExpect(status().isCreated());

        // when
        ResultActions result = createSource(accessToken, formatJson("RSS_2_0", ""));

        // then
        result.andExpect(status().isCreated()).andExpect(jsonPath("$.sourceId").isNumber());
    }

    @Test
    void 수집기_키_사전_확인을_통과해도_DB_유니크_키가_막으면_같은_409를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String extraFields = ", \"collectorKey\": \"" + FakeApiCollector.KEY + "\"";
        createSource(accessToken, formatJson("API", extraFields)).andExpect(status().isCreated());
        doReturn(false).when(sourceRepository).existsByCollectorKey(FakeApiCollector.KEY);

        // when
        ResultActions result = createSource(accessToken, formatJson("API", extraFields));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOURCE_COLLECTOR_KEY_DUPLICATED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("이미 등록된 수집기 키입니다."));
    }

    @Test
    void 같은_이름으로_URL만_다른_출처를_등록하면_409와_중복_오류를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String name = newSourceName();
        createSource(accessToken, sourceJson(name)).andExpect(status().isCreated());

        // when
        ResultActions result = createSource(accessToken, sourceJson(name));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOURCE_NAME_DUPLICATED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("이미 등록된 출처 이름입니다."));
    }

    @Test
    void 이름_앞뒤에_공백만_다르면_409를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String name = newSourceName();
        createSource(accessToken, sourceJson(" " + name + " ")).andExpect(status().isCreated());

        // when
        ResultActions result = createSource(accessToken, sourceJson(name));

        // then
        result.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SOURCE_NAME_DUPLICATED_EXCEPTION"));
    }

    @Test
    void 이름_사전_확인을_통과해도_DB_유니크_키가_막으면_같은_409를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String name = newSourceName();
        createSource(accessToken, sourceJson(name)).andExpect(status().isCreated());
        doReturn(false).when(sourceRepository).existsByName(name);

        // when
        ResultActions result = createSource(accessToken, sourceJson(name));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOURCE_NAME_DUPLICATED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("이미 등록된 출처 이름입니다."));
    }

    @Test
    void 기술_블로그_출처에_slug가_없으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = domainJson("TECH_BLOG", "");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.slug").value("기술 블로그 출처에는 slug를 입력해 주세요."));
    }

    @Test
    void slug에_대문자나_밑줄이_있으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = domainJson("TECH_BLOG", ", \"slug\": \"Toss_Blog\"");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.slug").value("slug는 영어 소문자와 숫자와 -만 입력해 주세요."));
    }

    @Test
    void 뉴스_출처에_slug가_있으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = domainJson("NEWS", ", \"slug\": \"news-test\"");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.slug").value("기술 블로그 출처에만 slug를 넣을 수 있습니다."));
    }

    @Test
    void Flyway로_넣은_토스와_같은_slug로_등록하면_409와_중복_오류를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = domainJson("TECH_BLOG", ", \"slug\": \"toss\"");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SOURCE_SLUG_DUPLICATED_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("이미 등록된 slug입니다."));
    }

    @Test
    void 기술_블로그_출처를_끄면_회사_목록과_글_조회에서_빠진다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        Source source = saveTechBlog();

        // when
        ResultActions result = changeEnabled(accessToken, source.getId(), "{\"enabled\": false}");

        // then
        result.andExpect(status().isNoContent());
        getCompanies()
                .andExpect(jsonPath("$[?(@.name == '%s')]", source.getName()).isEmpty());
        getArticles(source.getId())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TECH_BLOG_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 꺼진_기술_블로그_출처를_켜면_회사_목록과_글_조회에_다시_나온다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        Source source = saveTechBlog();
        source.changeEnabled(false);
        sourceRepository.saveAndFlush(source);

        // when
        ResultActions result = changeEnabled(accessToken, source.getId(), "{\"enabled\": true}");

        // then
        result.andExpect(status().isNoContent());
        getCompanies()
                .andExpect(jsonPath("$[?(@.name == '%s')]", source.getName()).isNotEmpty());
        getArticles(source.getId()).andExpect(status().isOk());
    }

    @Test
    void 이미_꺼진_출처를_다시_꺼도_204를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        Source source = saveTechBlog();
        changeEnabled(accessToken, source.getId(), "{\"enabled\": false}");

        // when
        ResultActions result = changeEnabled(accessToken, source.getId(), "{\"enabled\": false}");

        // then
        result.andExpect(status().isNoContent());
        assertThat(source.isEnabled()).isFalse();
    }

    @Test
    void 없는_출처의_사용_여부를_바꾸면_404() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");

        // when
        ResultActions result = changeEnabled(accessToken, Long.MAX_VALUE, "{\"enabled\": false}");

        // then
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("SOURCE_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 사용_여부를_넣지_않으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        Source source = saveTechBlog();

        // when
        ResultActions result = changeEnabled(accessToken, source.getId(), "{}");

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.enabled").value("사용 여부를 입력해 주세요."));
        assertThat(source.isEnabled()).isTrue();
    }

    @Test
    void 일반_회원이_사용_여부를_바꾸면_403() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
        Source source = saveTechBlog();

        // when
        ResultActions result = changeEnabled(accessToken, source.getId(), "{\"enabled\": false}");

        // then
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"));
        assertThat(source.isEnabled()).isTrue();
    }

    @Test
    void 관리자가_수집_상태를_조회하면_200과_출처별_마지막_수집을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        Source source = saveTechBlog();
        LocalDateTime startedAt = LocalDateTime.of(2026, 12, 16, 6, 0);
        CollectLog collectLog = new CollectLog(source.getId(), TriggerType.SCHEDULED, startedAt);
        collectLog.fail("테스트 실패", startedAt.plusMinutes(1));
        collectLogRepository.saveAndFlush(collectLog);

        // when
        ResultActions result = getCollectStatuses(accessToken);

        // then
        String path = "$[?(@.sourceId == %d)]".formatted(source.getId());
        result.andExpect(status().isOk())
                .andExpect(jsonPath(path + ".name").value(source.getName()))
                .andExpect(jsonPath(path + ".enabled").value(true))
                .andExpect(jsonPath(path + ".lastStatus").value("FAILED"))
                .andExpect(jsonPath(path + ".lastStartedAt").value("2026-12-16T06:00:00"))
                .andExpect(jsonPath(path + ".lastErrorMessage").value("테스트 실패"));
    }

    @Test
    void 일반_회원이_수집_상태를_조회하면_403() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");

        // when
        ResultActions result = getCollectStatuses(accessToken);

        // then
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"));
    }

    @Test
    void 로그인하지_않고_수집_상태를_조회하면_401() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/api/admin/sources/collect-status"));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED_EXCEPTION"));
    }

    @Test
    void 관리자가_수집_기록을_조회하면_200과_기록_목록을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        Source source = saveTechBlog();
        LocalDateTime startedAt = LocalDateTime.of(2026, 12, 16, 6, 0);
        CollectLog collectLog = new CollectLog(source.getId(), TriggerType.SCHEDULED, startedAt);
        collectLog.fail("테스트 실패", startedAt.plusMinutes(1));
        collectLogRepository.saveAndFlush(collectLog);

        // when
        ResultActions result = getCollectLogs(accessToken, source.getId());

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].triggerType").value("SCHEDULED"))
                .andExpect(jsonPath("$[0].startedAt").value("2026-12-16T06:00:00"))
                .andExpect(jsonPath("$[0].finishedAt").value("2026-12-16T06:01:00"))
                .andExpect(jsonPath("$[0].errorMessage").value("테스트 실패"));
    }

    @Test
    void 없는_출처의_수집_기록을_조회하면_404() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");

        // when
        ResultActions result = getCollectLogs(accessToken, Long.MAX_VALUE);

        // then
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("SOURCE_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 일반_회원이_수집_기록을_조회하면_403() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
        Source source = saveTechBlog();

        // when
        ResultActions result = getCollectLogs(accessToken, source.getId());

        // then
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"));
    }

    @Test
    void 로그인하지_않고_수집_기록을_조회하면_401() throws Exception {
        // given
        Source source = saveTechBlog();

        // when
        ResultActions result = mockMvc.perform(get("/api/admin/sources/{sourceId}/collect-logs", source.getId()));

        // then
        result.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED_EXCEPTION"));
    }

    private ResultActions getCollectStatuses(String accessToken) throws Exception {
        return mockMvc.perform(
                get("/api/admin/sources/collect-status").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private ResultActions getCollectLogs(String accessToken, Long sourceId) throws Exception {
        return mockMvc.perform(get("/api/admin/sources/{sourceId}/collect-logs", sourceId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private ResultActions createSource(String accessToken, String body) throws Exception {
        return mockMvc.perform(post("/api/admin/sources")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions changeEnabled(String accessToken, Long sourceId, String body) throws Exception {
        return mockMvc.perform(patch("/api/admin/sources/{sourceId}/enabled", sourceId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions getCompanies() throws Exception {
        return mockMvc.perform(get("/api/public/tech-blogs"));
    }

    private ResultActions getArticles(Long sourceId) throws Exception {
        return mockMvc.perform(get("/api/public/tech-blogs/{sourceId}/articles", sourceId));
    }

    private Source saveTechBlog() {
        String id = UUID.randomUUID().toString();
        return sourceRepository.saveAndFlush(new Source(
                "테스트 출처 " + id,
                "test-" + id,
                "https://blog.example.com/" + id + "/rss",
                SourceFormat.RSS_2_0,
                SourceDomain.TECH_BLOG,
                "0 0 * * * *",
                null,
                null,
                Source.DEFAULT_SUMMARY_MAX_LENGTH));
    }

    private String sourceJson(String name) {
        return sourceJson(name, "0 0 * * * *");
    }

    private String sourceJson(String name, String collectCron) {
        return """
                {"name": "%s", "url": "https://news.example.com/%s/rss", "format": "RSS_2_0",
                 "domain": "NEWS", "collectCron": "%s"}
                """.formatted(name, UUID.randomUUID(), collectCron);
    }

    private String formatJson(String format, String extraFields) {
        return """
                {"name": "%s", "url": "https://news.example.com/%s/rss", "format": "%s",
                 "domain": "NEWS", "collectCron": "0 0 * * * *"%s}
                """.formatted(newSourceName(), UUID.randomUUID(), format, extraFields);
    }

    private String domainJson(String domain, String extraFields) {
        return """
                {"name": "%s", "url": "https://blog.example.com/%s/rss", "format": "RSS_2_0",
                 "domain": "%s", "collectCron": "0 0 * * * *"%s}
                """.formatted(newSourceName(), UUID.randomUUID(), domain, extraFields);
    }

    private String urlJson(String url) {
        return """
                {"name": "%s", "url": "%s", "format": "RSS_2_0",
                 "domain": "NEWS", "collectCron": "0 0 * * * *"}
                """.formatted(newSourceName(), url);
    }

    private String newSourceName() {
        return "테스트 출처 " + UUID.randomUUID();
    }

    @TestConfiguration
    static class FakeApiCollectorConfig {

        @Bean
        FakeApiCollector fakeApiCollector() {
            return new FakeApiCollector();
        }
    }

    static class FakeApiCollector implements ApiCollector {

        static final String KEY = "TEST_API";

        @Override
        public String collectorKey() {
            return KEY;
        }

        @Override
        public CollectResult collect(ApiCollectContext context) {
            throw new UnsupportedOperationException();
        }
    }
}
