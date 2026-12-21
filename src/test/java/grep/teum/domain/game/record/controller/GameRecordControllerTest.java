package grep.teum.domain.game.record.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.mapper.OmokMapper;
import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class GameRecordControllerTest {

    private static final String URL = "/api/games/records/me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private GameRecordService gameRecordService;

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void 내_닉네임과_전적_최근_대국을_준다() throws Exception {
        Long me = memberRepository
                .save(Member.createByEmail("record-api-me@test.com", "pw", "전적API", "RECAPI0001"))
                .getId();
        Long rival = memberRepository
                .save(Member.createByEmail("record-api-rival@test.com", "pw", "전적API상대", "RECAPI0002"))
                .getId();
        OmokGame game = new OmokGame("rec-api-1", me, rival, Instant.now());
        game.resignBy(rival);
        gameRecordService.save(new OmokBoardResult(me, rival, new OmokMapper().toResponse(game)));

        mockMvc.perform(get(URL).header(
                                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(me, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.me.nickname").value("전적API"))
                .andExpect(jsonPath("$.me.wins").value(1))
                .andExpect(jsonPath("$.me.losses").value(0))
                .andExpect(jsonPath("$.me.draws").value(0))
                .andExpect(jsonPath("$.recentGames.length()").value(1))
                .andExpect(jsonPath("$.recentGames[0].gameId").value("rec-api-1"))
                .andExpect(jsonPath("$.recentGames[0].opponentNickname").value("전적API상대"))
                .andExpect(jsonPath("$.recentGames[0].result").value("WIN"))
                .andExpect(jsonPath("$.recentGames[0].moveCount").value(0))
                .andExpect(jsonPath("$.recentGames[0].endedAt").exists());
    }
}
