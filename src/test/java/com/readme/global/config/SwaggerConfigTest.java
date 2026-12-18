package com.readme.global.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

// Swagger 어노테이션은 ~ControllerDocs 인터페이스에 있다. 컨트롤러가 구현해도 문서에 그대로 나오는지 확인한다
@SpringBootTest
@AutoConfigureMockMvc
class SwaggerConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void Docs_인터페이스의_설명이_문서에_나온다() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/public/auth/signup'].post.summary")
                        .value("이메일 회원가입"))
                .andExpect(jsonPath("$.paths['/api/members/me'].get.summary").value("내 정보 조회"));
    }

    @Test
    void 공개_API는_자물쇠가_없고_나머지는_기본_자물쇠를_쓴다() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/public/auth/login'].post.security")
                        .isEmpty())
                .andExpect(jsonPath("$.paths['/api/members/me'].get.security").doesNotExist());
    }
}
