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

// 규칙 자체(5목·6목·대각선 등)는 OmokGameTest가 확인한다. 여기서는 요청이 규칙까지 가고 응답·에러로 돌아오는지 본다
@SpringBootTest
@AutoConfigureMockMvc
class PlaceStoneTest {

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
    void 돌을_두면_판에_놓이고_백_차례가_된다() throws Exception {
        place("BLACK", 7, 7)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.board[7][7]").value("BLACK"))
                .andExpect(jsonPath("$.turn").value("WHITE"))
                .andExpect(jsonPath("$.status").value("PLAYING"))
                .andExpect(jsonPath("$.lastMove.row").value(7))
                .andExpect(jsonPath("$.lastMove.col").value(7))
                .andExpect(jsonPath("$.moves.length()").value(1));
    }

    @Test
    void 다섯_개를_이으면_이기고_이긴_줄을_준다() throws Exception {
        for (int col = 0; col < 4; col++) {
            place("BLACK", 7, col);
            place("WHITE", 0, col);
        }

        place("BLACK", 7, 4)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLACK_WIN"))
                .andExpect(jsonPath("$.winLine.length()").value(5))
                .andExpect(jsonPath("$.resigned").value(false));
    }

    @Test
    void 상대_차례면_409() throws Exception {
        place("WHITE", 7, 7)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OMOK_NOT_YOUR_TURN_EXCEPTION"));
    }

    @Test
    void 돌이_있는_자리면_409() throws Exception {
        place("BLACK", 7, 7);

        place("WHITE", 7, 7)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OMOK_ALREADY_PLACED_EXCEPTION"));
    }

    @Test
    void 판_밖이면_400() throws Exception {
        place("BLACK", 15, 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OMOK_OUT_OF_BOARD_EXCEPTION"));
    }

    @Test
    void 끝난_판이면_409() throws Exception {
        for (int col = 0; col < 4; col++) {
            place("BLACK", 7, col);
            place("WHITE", 0, col);
        }
        place("BLACK", 7, 4);

        place("WHITE", 1, 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("OMOK_GAME_OVER_EXCEPTION"));
    }

    @Test
    void 없는_판이면_404() throws Exception {
        mockMvc.perform(post("/api/public/omok/games/{gameId}/moves", "nothing")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stone": "BLACK", "row": 7, "col": 7}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OMOK_GAME_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 좌표가_빠지면_400() throws Exception {
        mockMvc.perform(post("/api/public/omok/games/{gameId}/moves", gameId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stone": "BLACK", "row": 7}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.col").exists());
    }

    @Test
    void 없는_돌_색이면_400() throws Exception {
        place("RED", 7, 7)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON_EXCEPTION"));
    }

    private ResultActions place(String stone, int row, int col) throws Exception {
        return mockMvc.perform(post("/api/public/omok/games/{gameId}/moves", gameId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"stone": "%s", "row": %d, "col": %d}
                        """.formatted(stone, row, col)));
    }
}
