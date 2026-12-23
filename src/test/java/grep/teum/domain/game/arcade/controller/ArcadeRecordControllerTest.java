package grep.teum.domain.game.arcade.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.game.arcade.repository.ArcadeRecordRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// 처음 끝낸 게임의 빈 기록은 ArcadeRecordCreator가 따로 커밋해서 테스트 트랜잭션을 되돌려도 남는다.
// 그래서 @Transactional을 붙이지 않고, 끝나면 기록과 회원을 직접 지운다
@SpringBootTest
@AutoConfigureMockMvc
class ArcadeRecordControllerTest {

    private static final String URL = "/api/games/arcade/records";
    private static final String MY_URL = URL + "/me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private ArcadeRecordRepository arcadeRecordRepository;

    private Long memberId;
    private String bearer;

    @BeforeEach
    void setUp() {
        memberId = memberRepository
                .save(Member.createByEmail("arcade-api@test.com", "pw", "아케이드", "ARCADE0001"))
                .getId();
        bearer = "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
    }

    @AfterEach
    void tearDown() {
        arcadeRecordRepository.deleteAll(arcadeRecordRepository.findAllByMemberId(memberId));
        memberRepository.deleteById(memberId);
    }

    private ResultActions saveRecord(String game, int score, long elapsedMs) throws Exception {
        return mockMvc.perform(post(URL)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"game\":\"%s\",\"score\":%d,\"elapsedMs\":%d}".formatted(game, score, elapsedMs)));
    }

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(MY_URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"game\":\"PORT\",\"score\":1,\"elapsedMs\":1}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 끝낸_판이_없으면_모든_게임이_빈_기록으로_온다() throws Exception {
        mockMvc.perform(get(MY_URL).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].game").value("HTTP_STATUS"))
                .andExpect(jsonPath("$[0].maxScore").value(10))
                .andExpect(jsonPath("$[0].playCount").value(0))
                .andExpect(jsonPath("$[0].bestScore").isEmpty())
                .andExpect(jsonPath("$[4].game").value("MINESWEEPER_EXPERT"))
                .andExpect(jsonPath("$[4].maxScore").value(381));
    }

    @Test
    void 판을_남기면_최고_기록과_판_수가_바뀐다() throws Exception {
        saveRecord("MINESWEEPER_BEGINNER", 30, 40_000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newBest").value(true))
                .andExpect(jsonPath("$.record.playCount").value(1));
        saveRecord("MINESWEEPER_BEGINNER", 71, 95_000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newBest").value(true))
                .andExpect(jsonPath("$.record.bestScore").value(71))
                .andExpect(jsonPath("$.record.bestElapsedMs").value(95_000));
        saveRecord("MINESWEEPER_BEGINNER", 71, 120_000)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newBest").value(false))
                .andExpect(jsonPath("$.record.playCount").value(3))
                .andExpect(jsonPath("$.record.bestElapsedMs").value(95_000));

        mockMvc.perform(get(MY_URL).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[2].game").value("MINESWEEPER_BEGINNER"))
                .andExpect(jsonPath("$[2].playCount").value(3))
                .andExpect(jsonPath("$[2].bestScore").value(71))
                .andExpect(jsonPath("$[2].bestPlayedAt").exists())
                .andExpect(jsonPath("$[0].playCount").value(0));
    }

    @Test
    void 그_게임의_최고_점수를_넘으면_400이다() throws Exception {
        saveRecord("HTTP_STATUS", 11, 1_000)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ARCADE_SCORE_OUT_OF_RANGE_EXCEPTION"));
    }

    @Test
    void 점수가_음수거나_시간이_0이면_400이다() throws Exception {
        saveRecord("PORT", -1, 1_000)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
        saveRecord("PORT", 5, 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }

    @Test
    void 없는_게임이면_400이다() throws Exception {
        saveRecord("TETRIS", 1, 1_000).andExpect(status().isBadRequest());
    }
}
