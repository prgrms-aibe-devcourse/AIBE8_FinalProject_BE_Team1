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
    private static final String RANKING_URL = "/api/games/records/ranking";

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
        gameRecordService.save(new OmokBoardResult(me, rival, false, new OmokMapper().toResponse(game)));

        mockMvc.perform(get(URL).header(
                                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(me, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.me.nickname").value("전적API"))
                .andExpect(jsonPath("$.me.wins").value(1))
                .andExpect(jsonPath("$.me.losses").value(0))
                .andExpect(jsonPath("$.me.draws").value(0))
                .andExpect(jsonPath("$.me.score").value(1020))
                .andExpect(jsonPath("$.me.tier").value("JUNIOR"))
                .andExpect(jsonPath("$.me.winStreak").value(1))
                .andExpect(jsonPath("$.me.bestWinStreak").value(1))
                .andExpect(jsonPath("$.recentGames.length()").value(1))
                .andExpect(jsonPath("$.recentGames[0].gameId").value("rec-api-1"))
                .andExpect(jsonPath("$.recentGames[0].opponentNickname").value("전적API상대"))
                .andExpect(jsonPath("$.recentGames[0].result").value("WIN"))
                .andExpect(jsonPath("$.recentGames[0].moveCount").value(0))
                .andExpect(jsonPath("$.recentGames[0].endedAt").exists());
    }

    @Test
    void 랭킹을_로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(RANKING_URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void 닉네임으로_찾은_랭킹을_준다() throws Exception {
        Long me = memberRepository
                .save(Member.createByEmail("ranking-api-me@test.com", "pw", "랭킹API", "RANKAPI001"))
                .getId();
        Long rival = memberRepository
                .save(Member.createByEmail("ranking-api-rival@test.com", "pw", "랭킹API상대", "RANKAPI002"))
                .getId();
        OmokGame game = new OmokGame("ranking-api-1", me, rival, Instant.now());
        game.resignBy(rival);
        gameRecordService.save(new OmokBoardResult(me, rival, false, new OmokMapper().toResponse(game)));

        mockMvc.perform(get(RANKING_URL)
                        .param("nickname", "랭킹API")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(me, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rankers.length()").value(2))
                .andExpect(jsonPath("$.rankers[0].nickname").value("랭킹API"))
                .andExpect(jsonPath("$.rankers[0].rank").isNumber())
                .andExpect(jsonPath("$.rankers[0].wins").value(1))
                .andExpect(jsonPath("$.rankers[0].losses").value(0))
                .andExpect(jsonPath("$.rankers[0].draws").value(0))
                .andExpect(jsonPath("$.rankers[0].winRate").value(100.0))
                .andExpect(jsonPath("$.rankers[0].score").value(1020))
                .andExpect(jsonPath("$.rankers[0].tier").value("JUNIOR"))
                .andExpect(jsonPath("$.rankers[0].winStreak").value(1))
                .andExpect(jsonPath("$.rankers[1].score").value(985))
                .andExpect(jsonPath("$.rankers[1].tier").value("INTERN"))
                .andExpect(jsonPath("$.rankers[1].nickname").value("랭킹API상대"))
                .andExpect(jsonPath("$.rankers[1].winRate").value(0.0))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 쪽_번호가_음수면_400이다() throws Exception {
        Long me = memberRepository
                .save(Member.createByEmail("ranking-api-page@test.com", "pw", "랭킹쪽", "RANKAPI003"))
                .getId();

        mockMvc.perform(get(RANKING_URL)
                        .param("page", "-1")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(me, "USER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }
}
