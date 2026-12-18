package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.readme.domain.member.entity.Member;
import com.readme.domain.member.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

// 테스트가 끝나면 저장한 회원을 되돌린다
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void 회원가입하면_201과_회원_정보를_응답하고_비밀번호는_암호화해_저장한다() throws Exception {
        signup(" Test@Readme.com ", "password1!", " 영서 ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("test@readme.com"))
                .andExpect(jsonPath("$.nickname").value("영서"))
                .andExpect(jsonPath("$.friendCode").value(org.hamcrest.Matchers.matchesPattern("[A-Z0-9]{8}")))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.signInMethod").value("EMAIL"))
                .andExpect(jsonPath("$.password").doesNotExist());

        Member saved = memberRepository.findAll().stream()
                .filter(member -> "test@readme.com".equals(member.getEmail()))
                .findFirst()
                .orElseThrow();
        assertThat(saved.getPassword()).isNotEqualTo("password1!");
        assertThat(passwordEncoder.matches("password1!", saved.getPassword())).isTrue();
    }

    @Test
    void 이미_가입한_이메일이면_409() throws Exception {
        signup("test@readme.com", "password1!", "영서");

        signup("test@readme.com", "password1!", "태민")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL_EXCEPTION"));
    }

    @Test
    void 이미_쓰는_닉네임이면_409() throws Exception {
        signup("first@readme.com", "password1!", "영서");

        signup("second@readme.com", "password1!", "영서")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME_EXCEPTION"));
    }

    @Test
    void 비밀번호에_특수기호가_없으면_400() throws Exception {
        signup("test@readme.com", "password1", "영서")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").value("비밀번호는 8~64자이며 영문, 숫자, 특수기호를 모두 넣어 주세요."));
    }

    @Test
    void 닉네임이_2자보다_짧으면_400() throws Exception {
        signup("test@readme.com", "password1!", "영")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.nickname").value("닉네임은 2자 이상 10자 이하로 입력해 주세요."));
    }

    @Test
    void 이메일_형식이_아니면_400() throws Exception {
        signup("not-email", "password1!", "영서")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("올바른 이메일 형식으로 입력해 주세요."));
    }

    private ResultActions signup(String email, String password, String nickname) throws Exception {
        String body = """
                {"email": "%s", "password": "%s", "nickname": "%s"}
                """.formatted(email, password, nickname);
        return mockMvc.perform(post("/api/public/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
