package com.readme.domain.game.omok.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class UndoResignTest {

    @Autowired
    private MockMvc mockMvc;

    private String gameId;

    @BeforeEach
    void createGame() throws Exception {
        String body = mockMvc.perform(post("/api/public/omok/games"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        gameId = JsonPath.read(body, "$.id");
    }

    @Test
    void 무르면_마지막_돌이_빠지고_차례가_돌아온다() throws Exception {
        place("BLACK", 7, 7);
        place("WHITE", 7, 8);

        undo().andExpect(status().isOk())
                .andExpect(jsonPath("$.board[7][8]").doesNotExist())
                .andExpect(jsonPath("$.turn").value("WHITE"))
                .andExpect(jsonPath("$.moves.length()").value(1))
                .andExpect(jsonPath("$.lastMove.col").value(7));
    }

    @Test
    void 이긴_수를_무르면_다시_진행되고_같은_사람_차례다() throws Exception {
        blackWins();

        undo().andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLAYING"))
                .andExpect(jsonPath("$.winLine").isEmpty())
                .andExpect(jsonPath("$.turn").value("BLACK"));
    }

    @Test
    void 둔_수가_없으면_무를_수_없다() throws Exception {
        undo().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OMOK_NOTHING_TO_UNDO_EXCEPTION"));
    }

    @Test
    void 기권하면_상대가_이기고_기권으로_표시된다() throws Exception {
        place("BLACK", 7, 7);

        resign("WHITE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLACK_WIN"))
                .andExpect(jsonPath("$.resigned").value(true))
                .andExpect(jsonPath("$.winLine").isEmpty());
    }

    @Test
    void 기권한_판은_무를_수_없다() throws Exception {
        place("BLACK", 7, 7);
        resign("WHITE");

        undo().andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OMOK_NOTHING_TO_UNDO_EXCEPTION"));
    }

    @Test
    void 끝난_판에서는_기권할_수_없다() throws Exception {
        blackWins();

        resign("WHITE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OMOK_GAME_OVER_EXCEPTION"));
    }

    @Test
    void 기권할_돌_색이_빠지면_400() throws Exception {
        mockMvc.perform(post("/api/public/omok/games/{gameId}/resign", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.stone").exists());
    }

    @Test
    void 없는_판은_404() throws Exception {
        mockMvc.perform(post("/api/public/omok/games/{gameId}/undo", "nothing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OMOK_GAME_NOT_FOUND_EXCEPTION"));
    }

    // 흑이 7행에 가로 다섯 개, 백은 0행에 아무렇게나
    private void blackWins() throws Exception {
        for (int col = 0; col < 4; col++) {
            place("BLACK", 7, col);
            place("WHITE", 0, col);
        }
        place("BLACK", 7, 4).andExpect(jsonPath("$.status").value("BLACK_WIN"));
    }

    private ResultActions place(String stone, int row, int col) throws Exception {
        return mockMvc.perform(post("/api/public/omok/games/{gameId}/moves", gameId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"stone": "%s", "row": %d, "col": %d}
                        """.formatted(stone, row, col)));
    }

    private ResultActions undo() throws Exception {
        return mockMvc.perform(post("/api/public/omok/games/{gameId}/undo", gameId));
    }

    private ResultActions resign(String stone) throws Exception {
        return mockMvc.perform(post("/api/public/omok/games/{gameId}/resign", gameId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"stone": "%s"}
                        """.formatted(stone)));
    }
}
