package grep.teum.domain.game.forge.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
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
class ForgeControllerTest {

    private static final String URL = "/api/forge/catalog";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    private String tokenOfNewMember() {
        Long memberId = memberRepository
                .save(Member.createByEmail("forge-api@test.com", "pw", "대장간API", "FORGEAPI01"))
                .getId();
        return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
    }

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void 무기_희귀도별_강화표_결투_규칙을_준다() throws Exception {
        mockMvc.perform(get(URL).header(
                                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(1L, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kinds.length()").value(61))
                .andExpect(jsonPath("$.kinds[0].code").value("GREATSWORD"))
                .andExpect(jsonPath("$.kinds[0].typeLabel").value("검"))
                .andExpect(jsonPath("$.kinds[0].forms.length()").value(5))
                .andExpect(jsonPath("$.rarities.length()").value(5))
                .andExpect(jsonPath("$.rarities[2].code").value("EPIC"))
                .andExpect(jsonPath("$.rarities[2].enhanceTable.length()").value(19))
                .andExpect(jsonPath("$.rarities[2].enhanceTable[0].level").value(1))
                .andExpect(jsonPath("$.rarities[2].enhanceTable[0].cost").value(130))
                .andExpect(jsonPath("$.rarities[2].enhanceTable[0].success").value(765))
                .andExpect(jsonPath("$.chanceTotal").value(1000))
                .andExpect(jsonPath("$.weaponLimit").value(10))
                .andExpect(jsonPath("$.powerBonusTotal").value(1000))
                .andExpect(jsonPath("$.powerBonusPerMastery").value(4))
                .andExpect(jsonPath("$.duel.limitPerDay").value(10))
                .andExpect(jsonPath("$.duel.defenseRewardLimitPerDay").value(10))
                .andExpect(jsonPath("$.duel.luckPercent").value(10))
                .andExpect(jsonPath("$.duel.rewards.length()").value(12))
                .andExpect(jsonPath("$.duel.rewards[0].fromLevel").value(1))
                .andExpect(jsonPath("$.duel.rewards[6].fromLevel").value(15))
                .andExpect(jsonPath("$.duel.rewards[6].draw").value(2100000))
                .andExpect(jsonPath("$.duel.winRewardPercents.length()").value(6))
                .andExpect(jsonPath("$.duel.winRewardPercents[0].levelGap").value(-3))
                .andExpect(jsonPath("$.duel.winRewardPercents[0].percent").value(30))
                .andExpect(jsonPath("$.duel.winRewardPercents[5].percent").value(200));
    }

    @Test
    void 내_정보와_출석은_로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get("/api/forge/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/forge/attendance")).andExpect(status().isUnauthorized());
    }

    @Test
    void 처음_오면_첫_무기를_대표_무기로_가진_내_정보를_준다() throws Exception {
        mockMvc.perform(get("/api/forge/me").header(HttpHeaders.AUTHORIZATION, tokenOfNewMember()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("대장간API"))
                .andExpect(jsonPath("$.gold").value(0))
                .andExpect(jsonPath("$.attendedToday").value(false))
                .andExpect(jsonPath("$.attendanceStreak").value(0))
                .andExpect(jsonPath("$.representativeWeaponId").isNumber())
                .andExpect(jsonPath("$.remainingDuels").value(10))
                .andExpect(jsonPath("$.powerBonus").value(0));
    }

    @Test
    void 출석하면_골드를_주고_오늘_다시_하면_409다() throws Exception {
        String token = tokenOfNewMember();

        mockMvc.perform(post("/api/forge/attendance").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reward").value(200000))
                .andExpect(jsonPath("$.attendanceStreak").value(1))
                .andExpect(jsonPath("$.gold").value(200000));
        mockMvc.perform(post("/api/forge/attendance").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FORGE_ALREADY_ATTENDED_EXCEPTION"));
    }

    @Test
    void 랭킹과_도감은_로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get("/api/forge/ranking")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/forge/collection")).andExpect(status().isUnauthorized());
    }

    @Test
    void 처음_온_회원은_랭킹에_대표_무기로_오르고_도감에_한_칸이_있다() throws Exception {
        String token = tokenOfNewMember();
        mockMvc.perform(get("/api/forge/me").header(HttpHeaders.AUTHORIZATION, token));

        mockMvc.perform(get("/api/forge/ranking").param("nickname", "대장간API").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rankers.length()").value(1))
                .andExpect(jsonPath("$.rankers[0].nickname").value("대장간API"))
                .andExpect(jsonPath("$.rankers[0].rank").isNumber())
                .andExpect(jsonPath("$.rankers[0].level").value(1))
                .andExpect(jsonPath("$.rankers[0].power").value(100))
                .andExpect(jsonPath("$.rankers[0].name").isString())
                .andExpect(jsonPath("$.hasNext").value(false));
        mockMvc.perform(get("/api/forge/collection").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discovered.length()").value(1))
                .andExpect(jsonPath("$.discovered[0].tier").value(0))
                .andExpect(jsonPath("$.total").value(305));
    }

    @Test
    void 랭킹_쪽_번호가_음수면_400이다() throws Exception {
        mockMvc.perform(get("/api/forge/ranking")
                        .param("page", "-1")
                        .header(HttpHeaders.AUTHORIZATION, tokenOfNewMember()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }

    @Test
    void 결투는_로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(post("/api/forge/duels")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/forge/duels")).andExpect(status().isUnauthorized());
    }

    @Test
    void 더미와_결투하면_결과와_남은_횟수를_주고_기록에_남는다() throws Exception {
        String token = tokenOfNewMember();

        mockMvc.perform(post("/api/forge/duels").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duel.result").isString())
                .andExpect(jsonPath("$.duel.dummy").value(true))
                .andExpect(jsonPath("$.duel.myScore").isNumber())
                .andExpect(jsonPath("$.duel.opponentPower").value(94))
                .andExpect(jsonPath("$.rounds.length()").value(5))
                .andExpect(jsonPath("$.duel.myWeapon.level").value(1))
                .andExpect(jsonPath("$.remainingDuels").value(9));
        mockMvc.perform(get("/api/forge/duels").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void 무기를_잠그면_팔기가_409고_풀면_팔린다() throws Exception {
        String token = tokenOfNewMember();
        String profile = mockMvc.perform(get("/api/forge/me").header(HttpHeaders.AUTHORIZATION, token))
                .andReturn()
                .getResponse()
                .getContentAsString();
        int weaponId = JsonPath.read(profile, "$.representativeWeaponId");

        mockMvc.perform(put("/api/forge/weapons/{id}/lock", weaponId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/forge/weapons").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$[0].locked").value(true));
        mockMvc.perform(post("/api/forge/weapons/{id}/sell", weaponId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FORGE_WEAPON_LOCKED_EXCEPTION"));
        mockMvc.perform(delete("/api/forge/weapons/{id}/lock", weaponId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/forge/weapons/{id}/sell", weaponId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
    }
}
