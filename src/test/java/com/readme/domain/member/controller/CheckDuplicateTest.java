package com.readme.domain.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CheckDuplicateTest {

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void signup() throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "taken@readme.com", "password": "password1!", "nickname": "있는닉"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void 가입된_이메일은_대소문자와_공백이_달라도_쓸_수_없다() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-email").param("email", " Taken@Readme.com "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void 가입되지_않은_이메일은_쓸_수_있다() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-email").param("email", "new@readme.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void 이메일_형식이_틀리면_400() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-email").param("email", "not-email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void 쓰는_중인_닉네임은_쓸_수_없다() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-nickname").param("nickname", " 있는닉 "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void 새_닉네임은_쓸_수_있다() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-nickname").param("nickname", "새닉네임"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void 닉네임이_한_글자면_400() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-nickname").param("nickname", "가"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.nickname").exists());
    }

    @Test
    void 파라미터가_없으면_400() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-email")).andExpect(status().isBadRequest());
    }
}
