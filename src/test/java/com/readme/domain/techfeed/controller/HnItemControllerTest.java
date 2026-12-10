package com.readme.domain.techfeed.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readme.domain.techfeed.entity.HnItem;
import com.readme.domain.techfeed.repository.HnItemRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// 로컬 DB를 같이 쓰므로 기존 순위를 비우고, 최신글은 먼 미래 시각으로 넣는다. 테스트가 끝나면 되돌린다
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HnItemControllerTest {

    private static final LocalDateTime FUTURE = LocalDateTime.of(2099, 1, 1, 0, 0);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private HnItemRepository hnItemRepository;

    @BeforeEach
    void clearTopRanks() {
        hnItemRepository.updateAllTopRanksToNull(LocalDateTime.now());
    }

    @Test
    void 인기글은_순위순이고_순위_없는_글은_빠진다() throws Exception {
        save(700002L, FUTURE, 2);
        save(700001L, FUTURE, 1);
        save(700003L, FUTURE, null);

        mockMvc.perform(get("/api/public/tech-feeds/hacker-news/top"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].hnId").value(700001))
                .andExpect(jsonPath("$[0].topRank").value(1))
                .andExpect(jsonPath("$[1].hnId").value(700002))
                .andExpect(jsonPath("$[1].topRank").value(2));
    }

    @Test
    void 최신글은_최신순으로_30개까지만_나온다() throws Exception {
        for (int i = 0; i < 31; i++) {
            save(700100L + i, FUTURE.plusMinutes(i), null);
        }

        mockMvc.perform(get("/api/public/tech-feeds/hacker-news/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(30))
                .andExpect(jsonPath("$[0].hnId").value(700130))
                .andExpect(jsonPath("$[29].hnId").value(700101))
                .andExpect(jsonPath("$[*].hnId", not(hasItem(700100))));
    }

    @Test
    void 인기글이면서_최신글인_글은_두_응답에_모두_나온다() throws Exception {
        save(700201L, FUTURE.plusYears(1), 1);

        mockMvc.perform(get("/api/public/tech-feeds/hacker-news/top"))
                .andExpect(jsonPath("$[0].hnId").value(700201));
        mockMvc.perform(get("/api/public/tech-feeds/hacker-news/latest"))
                .andExpect(jsonPath("$[0].hnId").value(700201));
    }

    @Test
    void 응답에는_화면에_필요한_필드만_있다() throws Exception {
        save(700301L, FUTURE, 1);

        mockMvc.perform(get("/api/public/tech-feeds/hacker-news/top"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("글 700301"))
                .andExpect(jsonPath("$[0].link").value("https://example.com/700301"))
                .andExpect(jsonPath("$[0].discussionLink").value("https://news.ycombinator.com/item?id=700301"))
                .andExpect(jsonPath("$[0].postedAt").exists())
                .andExpect(jsonPath("$[0].id").doesNotExist())
                .andExpect(jsonPath("$[0].createdAt").doesNotExist());
    }

    private void save(Long hnId, LocalDateTime postedAt, Integer topRank) {
        hnItemRepository.save(new HnItem(hnId, "글 " + hnId, "https://example.com/" + hnId, postedAt, topRank));
    }
}
