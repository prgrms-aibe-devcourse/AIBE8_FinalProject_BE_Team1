package com.readme.global.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    // 경로에 컨트롤러가 없으므로 보안을 통과하면 404, 막히면 401·403이 나온다

    @Test
    void 공개_API는_로그인_없이_통과한다() throws Exception {
        mockMvc.perform(get("/api/public/anything")).andExpect(status().isNotFound());
    }

    @Test
    void 에러_응답_경로는_로그인_없이_통과한다() throws Exception {
        // 실제 서버는 404·500 응답을 /error에서 만든다. 막히면 공개 API의 에러도 401로 바뀐다
        mockMvc.perform(get("/error")).andExpect(status().is5xxServerError());
    }

    @Test
    void Swagger_문서는_로그인_없이_열린다() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void 로그인이_필요한_API는_로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/anything"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED_EXCEPTION"));
    }

    @Test
    @WithMockUser
    void 로그인이_필요한_API는_로그인하면_통과한다() throws Exception {
        mockMvc.perform(get("/api/anything")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "USER")
    void 관리자_API는_일반_사용자면_403() throws Exception {
        mockMvc.perform(get("/api/admin/anything"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 관리자_API는_관리자면_통과한다() throws Exception {
        mockMvc.perform(get("/api/admin/anything")).andExpect(status().isNotFound());
    }

    @Test
    void 프론트_개발_서버에서_CORS_요청을_허용한다() throws Exception {
        mockMvc.perform(options("/api/public/anything")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void 허용하지_않은_주소의_CORS_요청은_막는다() throws Exception {
        mockMvc.perform(options("/api/public/anything")
                        .header("Origin", "http://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
