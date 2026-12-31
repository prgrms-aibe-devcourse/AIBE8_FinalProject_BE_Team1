package grep.teum.domain.techfeed.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.keyword.dto.response.KeywordFileResponse.KeywordItem;
import grep.teum.domain.keyword.service.KeywordService;
import grep.teum.domain.techfeed.entity.HnItem;
import grep.teum.domain.techfeed.entity.HnItemTag;
import grep.teum.domain.techfeed.repository.GeekNewsTagRepository;
import grep.teum.domain.techfeed.repository.HnItemRepository;
import grep.teum.domain.techfeed.repository.HnItemTagRepository;
import grep.teum.global.security.JwtProvider;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TechFeedSubscriptionControllerTest {

    private static final Long MEMBER_ID = 990_302L;
    private static final String BASE_URL = "/api/tech-feeds/subscriptions";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private KeywordService keywordService;

    @Autowired
    private HnItemRepository hnItemRepository;

    @Autowired
    private HnItemTagRepository hnItemTagRepository;

    @Autowired
    private GeekNewsTagRepository geekNewsTagRepository;

    private String accessToken;
    private KeywordItem keyword;

    @BeforeEach
    void setUp() {
        accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
        keyword = keywordService.getKeywordFile().getFirst().keywords().getFirst();
    }

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(BASE_URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(BASE_URL + "/blocks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(BASE_URL + "/1/articles")).andExpect(status().isUnauthorized());
    }

    @Test
    void 새로_구독하면_201_이미_구독했으면_200이고_목록에_보인다() throws Exception {
        subscribe(keyword.word())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.keywordId").value(keyword.keywordId()))
                .andExpect(jsonPath("$.word").value(keyword.word()));
        subscribe(keyword.word()).andExpect(status().isOk());

        mockMvc.perform(get(BASE_URL).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limit").value(10))
                .andExpect(jsonPath("$.subscriptions[0].keywordId").value(keyword.keywordId()))
                .andExpect(jsonPath("$.subscriptions[0].userAdded").value(false))
                .andExpect(jsonPath("$.subscriptions.length()").value(1));
    }

    @Test
    void 등록할_수_없는_단어와_빈_단어는_400이다() throws Exception {
        subscribe("2026!!")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("KEYWORD_LETTER_REQUIRED_EXCEPTION"));
        subscribe(" ").andExpect(status().isBadRequest());
    }

    @Test
    void 해제하면_204다() throws Exception {
        subscribe(keyword.word());

        mockMvc.perform(delete(BASE_URL + "/" + keyword.keywordId()).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete(BASE_URL + "/" + keyword.keywordId()).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isNoContent());
    }

    @Test
    void 블록은_키워드마다_전체_수와_글_배열이다() throws Exception {
        HnItem item = saveTaggedItem();
        subscribe(keyword.word());

        mockMvc.perform(get(BASE_URL + "/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].keywordId").value(keyword.keywordId()))
                .andExpect(jsonPath("$[0].word").value(keyword.word()))
                .andExpect(jsonPath("$[0].totalCount").value(1))
                .andExpect(jsonPath("$[0].articles[0].source").value("Hacker News"))
                .andExpect(jsonPath("$[0].articles[0].id").value(item.getId()))
                .andExpect(jsonPath("$[0].articles[0].title").value("subscribed title"))
                .andExpect(jsonPath("$[0].articles[0].discussionLink").value(item.getDiscussionLink()))
                .andExpect(jsonPath("$[0].articles[0].date").value("2026-12-21T09:00:00"));
    }

    @Test
    void 키워드_글_목록은_CursorResponse이다() throws Exception {
        HnItem item = saveTaggedItem();
        subscribe(keyword.word());

        mockMvc.perform(get(BASE_URL + "/" + keyword.keywordId() + "/articles")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(item.getId()))
                .andExpect(jsonPath("$.items[0].source").value("Hacker News"))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 키워드_글_목록은_구독하지_않았으면_404_커서가_틀리면_400이다() throws Exception {
        String url = BASE_URL + "/" + keyword.keywordId() + "/articles";
        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer())).andExpect(status().isNotFound());

        subscribe(keyword.word());
        mockMvc.perform(get(url).param("cursor", "!!!").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isBadRequest());
    }

    // 로컬 DB에 실제 수집한 글이 있으면 결과에 섞이므로 지우고 시작한다 (테스트가 끝나면 되돌아간다)
    private HnItem saveTaggedItem() {
        hnItemTagRepository.deleteAllInBatch();
        hnItemRepository.deleteAllInBatch();
        geekNewsTagRepository.deleteAllInBatch();
        HnItem item = hnItemRepository.save(
                new HnItem(7_300_001L, "subscribed title", null, LocalDateTime.of(2026, 12, 21, 9, 0), null));
        hnItemTagRepository.save(new HnItemTag(item, keyword.keywordId()));
        return item;
    }

    private ResultActions subscribe(String word) throws Exception {
        return mockMvc.perform(post(BASE_URL)
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"" + word + "\"}"));
    }

    private String bearer() {
        return "Bearer " + accessToken;
    }
}
