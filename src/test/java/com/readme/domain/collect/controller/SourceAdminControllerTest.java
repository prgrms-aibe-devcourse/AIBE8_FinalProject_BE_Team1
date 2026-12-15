package com.readme.domain.collect.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readme.global.security.JwtProvider;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SourceAdminControllerTest {

    private static final Long MEMBER_ID = 990_201L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Test
    void 관리자가_출처를_등록하면_201과_새_출처_id를_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = sourceJson("테스트 출처");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isCreated()).andExpect(jsonPath("$.sourceId").isNumber());
    }

    @Test
    void 일반_회원이_출처를_등록하면_403() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "USER");
        String body = sourceJson("테스트 출처");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"));
    }

    @Test
    void 출처_이름이_비어_있으면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = sourceJson("");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.name").value("출처 이름을 입력해 주세요."));
    }

    @Test
    void 수집_주기가_틀리면_400과_틀린_칸을_준다() throws Exception {
        // given
        String accessToken = jwtProvider.createAccessToken(MEMBER_ID, "ADMIN");
        String body = sourceJson("테스트 출처", "0 * * * *");

        // when
        ResultActions result = createSource(accessToken, body);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.collectCron").value("올바른 수집 주기를 입력해 주세요."));
    }

    private ResultActions createSource(String accessToken, String body) throws Exception {
        return mockMvc.perform(post("/api/admin/sources")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String sourceJson(String name) {
        return sourceJson(name, "0 0 * * * *");
    }

    private String sourceJson(String name, String collectCron) {
        return """
                {"name": "%s", "url": "https://news.example.com/%s/rss", "format": "RSS_2_0",
                 "domain": "NEWS", "collectCron": "%s"}
                """.formatted(name, UUID.randomUUID(), collectCron);
    }
}
