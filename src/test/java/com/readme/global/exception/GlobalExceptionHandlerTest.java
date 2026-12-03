package com.readme.global.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// 예외를 던지면 어떤 응답이 나가는지 보여 주는 테스트. 실제 도메인 없이 테스트 전용 컨트롤러로 확인한다
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void BusinessException을_던지면_ErrorCode의_상태코드와_코드_메시지로_응답한다() throws Exception {
        mockMvc.perform(get("/test/business"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("접근 권한이 없습니다."))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void Valid_검증에_실패하면_필드별_메시지를_errors에_담는다() throws Exception {
        mockMvc.perform(post("/test/valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"))
                .andExpect(jsonPath("$.errors.email").value("이메일은 필수입니다."));
    }

    @Test
    void JSON_형식이_잘못되면_400() throws Exception {
        mockMvc.perform(post("/test/valid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{잘못된 JSON"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON_EXCEPTION"));
    }

    @Test
    void 경로_값의_타입이_다르면_400() throws Exception {
        mockMvc.perform(get("/test/posts/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_TYPE_EXCEPTION"));
    }

    @Test
    void 지원하지_않는_HTTP_메서드면_405() throws Exception {
        mockMvc.perform(post("/test/business"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED_EXCEPTION"));
    }

    @Test
    void 처리하지_못한_예외는_500이고_내부_메시지를_보여_주지_않는다() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR_EXCEPTION"))
                .andExpect(jsonPath("$.message").value("서버 오류가 발생했습니다."));
    }

    @RestController
    static class TestController {

        @GetMapping("/test/business")
        void throwBusinessException() {
            throw new BusinessException(ErrorCode.FORBIDDEN_EXCEPTION);
        }

        @PostMapping("/test/valid")
        void validate(@Valid @RequestBody SignupRequest request) {}

        @GetMapping("/test/posts/{postId}")
        void getPost(@PathVariable Long postId) {}

        @GetMapping("/test/unexpected")
        void throwUnexpectedException() {
            throw new IllegalStateException("DB 비밀번호: 1234 같은 내부 정보");
        }
    }

    record SignupRequest(@NotBlank(message = "이메일은 필수입니다.") String email) {}
}
