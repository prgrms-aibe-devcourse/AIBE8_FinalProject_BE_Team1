package grep.teum.domain.game.omok.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.omok.service.OmokMatchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// 혼자 두기 API(로그인 없음)로 실시간 대전 판을 바꾸면 마감·승패가 어긋난다. 대전 판은 거절하는지 본다 (#177)
@SpringBootTest
@AutoConfigureMockMvc
class BattleGameRestTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OmokMatchService omokMatchService;

    private String gameId;

    // 다른 테스트와 겹치지 않는 회원 번호로 대전 판을 만든다
    @BeforeEach
    void matchGame() {
        long black = System.nanoTime();
        omokMatchService.match(black);
        OmokGame game = omokMatchService.match(black + 1).orElseThrow();
        gameId = game.getId();
    }

    private void expectNotPlayer(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("OMOK_NOT_PLAYER_EXCEPTION"));
    }

    @Test
    void 대전_판에_두면_403() throws Exception {
        expectNotPlayer(mockMvc.perform(post("/api/public/omok/games/" + gameId + "/moves")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stone\":\"BLACK\",\"row\":7,\"col\":7}")));
    }

    @Test
    void 대전_판을_무르면_403() throws Exception {
        expectNotPlayer(mockMvc.perform(post("/api/public/omok/games/" + gameId + "/undo")));
    }

    @Test
    void 대전_판에서_기권하면_403() throws Exception {
        expectNotPlayer(mockMvc.perform(post("/api/public/omok/games/" + gameId + "/resign")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stone\":\"BLACK\"}")));
    }

    @Test
    void 거절된_뒤에도_판은_그대로다() throws Exception {
        mockMvc.perform(post("/api/public/omok/games/" + gameId + "/resign")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stone\":\"BLACK\"}"));

        mockMvc.perform(get("/api/public/omok/games/" + gameId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLAYING"))
                .andExpect(jsonPath("$.resigned").value(false))
                .andExpect(jsonPath("$.deadline").isNotEmpty());
    }
}
