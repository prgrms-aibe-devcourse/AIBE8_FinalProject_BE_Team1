package grep.teum.domain.game.forge.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.global.security.JwtProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ForgeControllerTest {

    private static final String URL = "/api/forge/catalog";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void 무기_희귀도별_강화표_결투_규칙을_준다() throws Exception {
        mockMvc.perform(get(URL).header(
                                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(1L, "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kinds.length()").value(18))
                .andExpect(jsonPath("$.kinds[0].code").value("WANDERER"))
                .andExpect(jsonPath("$.kinds[0].typeLabel").value("검"))
                .andExpect(jsonPath("$.kinds[0].tierNames.length()").value(4))
                .andExpect(jsonPath("$.rarities.length()").value(3))
                .andExpect(jsonPath("$.rarities[2].code").value("EPIC"))
                .andExpect(jsonPath("$.rarities[2].enhanceTable.length()").value(19))
                .andExpect(jsonPath("$.rarities[2].enhanceTable[0].level").value(1))
                .andExpect(jsonPath("$.rarities[2].enhanceTable[0].cost").value(130))
                .andExpect(jsonPath("$.rarities[2].enhanceTable[0].success").value(900))
                .andExpect(jsonPath("$.chanceTotal").value(1000))
                .andExpect(jsonPath("$.duel.limitPerDay").value(10))
                .andExpect(jsonPath("$.duel.defenseRewardLimitPerDay").value(10))
                .andExpect(jsonPath("$.duel.luckPercent").value(5))
                .andExpect(jsonPath("$.duel.rewards[2].fromLevel").value(15))
                .andExpect(jsonPath("$.duel.rewards[2].draw").value(140000))
                .andExpect(jsonPath("$.duel.winRewardPercents.length()").value(6))
                .andExpect(jsonPath("$.duel.winRewardPercents[0].levelGap").value(-3))
                .andExpect(jsonPath("$.duel.winRewardPercents[0].percent").value(30))
                .andExpect(jsonPath("$.duel.winRewardPercents[5].percent").value(200));
    }
}
