package com.readme.domain.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BannedNicknameTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 금칙어가_들어간_닉네임으로_가입하면_400() throws Exception {
        signup("나는관리자다")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BANNED_NICKNAME_EXCEPTION"));
    }

    @Test
    void 대소문자와_공백을_바꿔도_금칙어로_본다() throws Exception {
        signup("Ad Min01").andExpect(status().isBadRequest());
    }

    @Test
    void 금칙어가_없으면_가입된다() throws Exception {
        signup("평범한닉").andExpect(status().isCreated());
    }

    @Test
    void 중복_확인에서도_금칙어는_쓸_수_없다() throws Exception {
        mockMvc.perform(get("/api/public/auth/check-nickname").param("nickname", "운영자1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    private ResultActions signup(String nickname) throws Exception {
        return mockMvc.perform(post("/api/public/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "banned@readme.com", "password": "password1!", "nickname": "%s"}
                        """.formatted(nickname)));
    }
}
