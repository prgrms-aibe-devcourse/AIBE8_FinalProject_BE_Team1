package grep.teum.domain.salary.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.global.security.JwtProvider;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class WorkRecordControllerTest {

    private static final String URL = "/api/members/me/work-records";
    private static final Long ME = 9_000_457_001L;
    private static final Long OTHER = 9_000_457_002L;
    private static final String WORKED = """
            {"startTime": "09:00", "endTime": "21:00"}""";
    private static final String WORKING = """
            {"startTime": "08:30", "endTime": null}""";
    private static final String UNPAID_LEAVE = """
            {"unpaidLeave": true}""";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private String bearer(Long memberId) {
        return "Bearer " + jwtProvider.createAccessToken(memberId, "USER");
    }

    private ResultActions save(Long memberId, String workDate, String body) throws Exception {
        return mockMvc.perform(put(URL + "/{workDate}", workDate)
                .header(HttpHeaders.AUTHORIZATION, bearer(memberId))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions getRecords(Long memberId, String month) throws Exception {
        return mockMvc.perform(get(URL).param("month", month).header(HttpHeaders.AUTHORIZATION, bearer(memberId)));
    }

    @Test
    void 그달의_내_기록만_날짜순으로_온다() throws Exception {
        // given
        save(ME, "2026-11-30", WORKED).andExpect(status().isNoContent());
        save(ME, "2026-10-31", WORKING).andExpect(status().isNoContent());
        save(ME, "2026-10-01", WORKED).andExpect(status().isNoContent());
        save(OTHER, "2026-10-15", WORKED).andExpect(status().isNoContent());

        // when
        ResultActions result = getRecords(ME, "2026-10");

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].workDate").value("2026-10-01"))
                .andExpect(jsonPath("$[0].startTime").value("09:00"))
                .andExpect(jsonPath("$[0].endTime").value("21:00"))
                .andExpect(jsonPath("$[1].workDate").value("2026-10-31"))
                .andExpect(jsonPath("$[1].endTime").isEmpty());
    }

    @Test
    void 같은_날짜를_다시_저장하면_새_값으로_바뀐다() throws Exception {
        // given
        String today = LocalDate.now().toString();
        save(ME, today, WORKING).andExpect(status().isNoContent());

        // when
        save(ME, today, WORKED).andExpect(status().isNoContent());

        // then
        getRecords(ME, today.substring(0, 7))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].endTime").value("21:00"));
    }

    @Test
    void 무급휴가는_시각_없이_저장되고_다시_근무로_바꿀_수_있다() throws Exception {
        // given
        save(ME, "2026-10-01", WORKED).andExpect(status().isNoContent());

        // when
        save(ME, "2026-10-01", UNPAID_LEAVE).andExpect(status().isNoContent());

        // then
        getRecords(ME, "2026-10")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].unpaidLeave").value(true))
                .andExpect(jsonPath("$[0].startTime").isEmpty())
                .andExpect(jsonPath("$[0].endTime").isEmpty());

        // when
        save(ME, "2026-10-01", WORKED).andExpect(status().isNoContent());

        // then
        getRecords(ME, "2026-10")
                .andExpect(jsonPath("$[0].unpaidLeave").value(false))
                .andExpect(jsonPath("$[0].startTime").value("09:00"));
    }

    @Test
    void 하루_기록만_지운다() throws Exception {
        // given
        save(ME, "2026-10-01", WORKED).andExpect(status().isNoContent());
        save(ME, "2026-10-02", WORKED).andExpect(status().isNoContent());
        save(OTHER, "2026-10-01", WORKED).andExpect(status().isNoContent());

        // when
        mockMvc.perform(delete(URL + "/2026-10-01").header(HttpHeaders.AUTHORIZATION, bearer(ME)))
                .andExpect(status().isNoContent());

        // then
        getRecords(ME, "2026-10")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].workDate").value("2026-10-02"));
        getRecords(OTHER, "2026-10").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void 앞으로_올_날짜는_400이다() throws Exception {
        save(ME, LocalDate.now().plusDays(1).toString(), WORKED)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WORK_RECORD_FUTURE_DATE_EXCEPTION"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"startTime\": \"18:00\", \"endTime\": \"09:00\"}",
                "{\"startTime\": \"09:00\", \"endTime\": \"09:00\"}",
                "{\"endTime\": \"21:00\"}",
                "{\"unpaidLeave\": true, \"startTime\": \"09:00\"}",
                "{\"unpaidLeave\": true, \"endTime\": \"18:00\"}"
            })
    void 시각이_없거나_순서가_틀리거나_무급휴가에_시각이_있으면_400이다(String body) throws Exception {
        save(ME, "2026-10-01", body).andExpect(status().isBadRequest());
    }

    @Test
    void 달의_모양이_틀리면_400이다() throws Exception {
        getRecords(ME, "2026-13").andExpect(status().isBadRequest());
    }

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(URL).param("month", "2026-10")).andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴_회원을_정리하면_그_회원의_기록만_지운다() throws Exception {
        // given
        save(ME, "2026-10-01", WORKED).andExpect(status().isNoContent());
        save(OTHER, "2026-10-01", WORKED).andExpect(status().isNoContent());

        // when
        eventPublisher.publishEvent(new MembersClearedEvent(List.of(ME)));

        // then
        getRecords(ME, "2026-10").andExpect(jsonPath("$.length()").value(0));
        getRecords(OTHER, "2026-10").andExpect(jsonPath("$.length()").value(1));
    }
}
