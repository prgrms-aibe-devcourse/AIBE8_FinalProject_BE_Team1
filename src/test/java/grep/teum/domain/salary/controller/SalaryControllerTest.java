package grep.teum.domain.salary.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.global.security.JwtProvider;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SalaryControllerTest {

    private static final String URL = "/api/members/me/salary";
    private static final Long ME = 9_000_454_001L;
    private static final Long OTHER = 9_000_454_002L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private String bearer(Long memberId) {
        return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
    }

    private ResultActions save(Long memberId, String annualSalary, String start, String end) throws Exception {
        return mockMvc.perform(put(URL).header(HttpHeaders.AUTHORIZATION, bearer(memberId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"annualSalary": %s, "workStartTime": "%s", "workEndTime": "%s"}
                        """.formatted(annualSalary, start, end)));
    }

    private ResultActions getSalary(Long memberId) throws Exception {
        return mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
    }

    @Test
    void 다시_저장하면_새_값으로_바뀌고_내_값만_조회한다() throws Exception {
        // given
        save(ME, "36000000", "09:00", "18:00").andExpect(status().isNoContent());

        // when
        save(ME, "48000000", "10:30", "19:30").andExpect(status().isNoContent());

        // then
        getSalary(ME)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.annualSalary").value(48000000))
                .andExpect(jsonPath("$.workStartTime").value("10:30"))
                .andExpect(jsonPath("$.workEndTime").value("19:30"));
        getSalary(OTHER).andExpect(status().isNoContent());
    }

    @Test
    void 지우면_조회되지_않는다() throws Exception {
        // given
        save(ME, "36000000", "09:00", "18:00").andExpect(status().isNoContent());

        // when
        mockMvc.perform(delete(URL).header(HttpHeaders.AUTHORIZATION, bearer(ME)))
                .andExpect(status().isNoContent());

        // then
        getSalary(ME).andExpect(status().isNoContent());
    }

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({
        "0, 09:00, 18:00",
        "-1, 09:00, 18:00",
        "null, 09:00, 18:00",
        "36000000, 18:00, 09:00",
        "36000000, 09:00, 09:00",
        "36000000, 25:00, 26:00"
    })
    void 연봉이_0_이하이거나_퇴근이_출근보다_늦지_않으면_400이다(String annualSalary, String start, String end) throws Exception {
        // when
        save(ME, annualSalary, start, end).andExpect(status().isBadRequest());

        // then
        getSalary(ME).andExpect(status().isNoContent());
    }

    @Test
    void 탈퇴_회원을_정리하면_그_회원의_연봉만_지운다() throws Exception {
        // given
        save(ME, "36000000", "09:00", "18:00").andExpect(status().isNoContent());
        save(OTHER, "36000000", "09:00", "18:00").andExpect(status().isNoContent());

        // when
        eventPublisher.publishEvent(new MembersClearedEvent(List.of(ME)));

        // then
        getSalary(ME).andExpect(status().isNoContent());
        getSalary(OTHER).andExpect(status().isOk());
    }
}
