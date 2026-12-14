package com.readme.domain.game.omok.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

// 판은 메모리에만 있어서 DB를 쓰지 않는다. 로그인 없이 부른다 (비로그인도 게임을 할 수 있음)
@SpringBootTest
@AutoConfigureMockMvc
class OmokControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 새_판은_흑_차례인_빈_판이다() throws Exception {
        mockMvc.perform(post("/api/public/omok/games"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.size").value(15))
                .andExpect(jsonPath("$.board.length()").value(15))
                .andExpect(jsonPath("$.board[7][7]").doesNotExist())
                .andExpect(jsonPath("$.turn").value("BLACK"))
                .andExpect(jsonPath("$.status").value("PLAYING"))
                .andExpect(jsonPath("$.lastMove").doesNotExist())
                .andExpect(jsonPath("$.moves").isEmpty())
                .andExpect(jsonPath("$.winLine").isEmpty())
                .andExpect(jsonPath("$.resigned").value(false));
    }

    @Test
    void 만든_판을_판_번호로_다시_받는다() throws Exception {
        String body = mockMvc.perform(post("/api/public/omok/games"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String gameId = JsonPath.read(body, "$.id");

        mockMvc.perform(get("/api/public/omok/games/{gameId}", gameId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId))
                .andExpect(jsonPath("$.status").value("PLAYING"));
    }

    @Test
    void 없는_판은_404() throws Exception {
        mockMvc.perform(get("/api/public/omok/games/{gameId}", "nothing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OMOK_GAME_NOT_FOUND_EXCEPTION"));
    }
}
