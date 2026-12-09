package com.readme.domain.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.readme.domain.member.entity.Member;
import com.readme.domain.member.repository.MemberRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChangeNicknameTest {

    private static final String EMAIL = "nick@readme.com";
    private static final String PASSWORD = "password1!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private String accessToken;
    private String refreshToken;

    @BeforeEach
    void signupAndLogin() throws Exception {
        signup(EMAIL, "처음닉");
        MvcResult result = mockMvc.perform(post("/api/public/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        refreshToken = result.getResponse().getCookie("refreshToken").getValue();
    }

    @AfterEach
    void deleteRefreshToken() {
        redisTemplate.delete("refresh_token:" + refreshToken);
        redisTemplate.delete("member_refresh_tokens:" + member().getId());
    }

    @Test
    void 가입_후_첫_변경은_바로_되고_변경_시각이_남는다() throws Exception {
        change(" 새닉네임 ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("새닉네임"));

        assertThat(member().getNicknameUpdatedAt()).isNotNull();
    }

    @Test
    void 바꾼_지_7일이_안_됐으면_429와_바꿀_수_있는_시각() throws Exception {
        change("새닉네임").andExpect(status().isOk());

        change("또새닉")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("NICKNAME_CHANGE_TOO_SOON_EXCEPTION"))
                .andExpect(jsonPath("$.errors.changeableAt").exists());
    }

    @Test
    void 바꾼_지_7일이_지나면_다시_바꿀_수_있다() throws Exception {
        change("새닉네임").andExpect(status().isOk());
        ReflectionTestUtils.setField(
                member(), "nicknameUpdatedAt", LocalDateTime.now().minusDays(7));

        change("또새닉")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("또새닉"));
    }

    @Test
    void 지금과_같은_닉네임이면_바꾸지_않고_7일_제한도_시작하지_않는다() throws Exception {
        change("처음닉").andExpect(status().isOk());

        assertThat(member().getNicknameUpdatedAt()).isNull();
    }

    @Test
    void 금칙어면_400_다른_사람이_쓰면_409_한_글자면_400() throws Exception {
        signup("other@readme.com", "남의닉");

        change("관리자닉")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BANNED_NICKNAME_EXCEPTION"));
        change("남의닉").andExpect(status().isConflict());
        change("가")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.nickname").exists());
    }

    private ResultActions change(String nickname) throws Exception {
        return mockMvc.perform(patch("/api/members/me/nickname")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nickname": "%s"}
                        """.formatted(nickname)));
    }

    private void signup(String email, String nickname) throws Exception {
        mockMvc.perform(post("/api/public/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s", "nickname": "%s"}
                                """.formatted(email, PASSWORD, nickname)))
                .andExpect(status().isCreated());
    }

    private Member member() {
        return memberRepository.findByEmail(EMAIL).orElseThrow();
    }
}
