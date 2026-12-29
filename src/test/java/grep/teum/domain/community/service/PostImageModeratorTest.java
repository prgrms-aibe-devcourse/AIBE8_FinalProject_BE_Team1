package grep.teum.domain.community.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import grep.teum.domain.community.enums.PostImageType;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

@RestClientTest(value = PostImageModerator.class, properties = "OPENAI_API_KEY=test-key")
class PostImageModeratorTest {

    private static final byte[] FILE = {1, 2, 3};

    @Autowired
    private PostImageModerator postImageModerator;

    @Autowired
    private MockRestServiceServer server;

    @Test
    void 키와_사진을_보내고_성적인_사진이면_막는다() {
        server.expect(requestTo(PostImageModerator.URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andExpect(jsonPath("$.model").value("omni-moderation-latest"))
                .andExpect(jsonPath("$.input[0].type").value("image_url"))
                .andExpect(jsonPath("$.input[0].image_url.url").value("data:image/png;base64,AQID"))
                .andRespond(withSuccess(
                        "{\"results\":[{\"flagged\":true,\"categories\":{\"sexual\":true,\"violence\":false}}]}",
                        MediaType.APPLICATION_JSON));

        assertThat(postImageModerator.isAdult(FILE, PostImageType.PNG)).isTrue();
    }

    @Test
    void 폭력으로만_걸린_사진은_막지_않는다() {
        server.expect(requestTo(PostImageModerator.URL))
                .andRespond(withSuccess(
                        "{\"results\":[{\"flagged\":true,\"categories\":{\"sexual\":false,\"violence\":true}}]}",
                        MediaType.APPLICATION_JSON));

        assertThat(postImageModerator.isAdult(FILE, PostImageType.JPEG)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"results\":[]}", "{\"results\":[{}]}", "{\"results\":[{\"categories\":{}}]}"})
    void 결과가_없는_응답이면_통과시키지_않는다(String body) {
        server.expect(requestTo(PostImageModerator.URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertFailure(ErrorCode.POST_IMAGE_UNAVAILABLE_EXCEPTION);
    }

    @ParameterizedTest
    @CsvSource({
        "BAD_REQUEST, INVALID_POST_IMAGE_EXCEPTION",
        "UNAUTHORIZED, POST_IMAGE_UNAVAILABLE_EXCEPTION",
        "TOO_MANY_REQUESTS, POST_IMAGE_UNAVAILABLE_EXCEPTION",
        "INTERNAL_SERVER_ERROR, POST_IMAGE_UNAVAILABLE_EXCEPTION"
    })
    void 오류로_답하면_통과시키지_않는다(HttpStatus status, ErrorCode errorCode) {
        server.expect(requestTo(PostImageModerator.URL)).andRespond(withStatus(status));

        assertFailure(errorCode);
    }

    @Test
    void 연결하지_못하면_통과시키지_않는다() {
        server.expect(requestTo(PostImageModerator.URL)).andRespond(withException(new IOException("timeout")));

        assertFailure(ErrorCode.POST_IMAGE_UNAVAILABLE_EXCEPTION);
    }

    private void assertFailure(ErrorCode errorCode) {
        assertThatThrownBy(() -> postImageModerator.isAdult(FILE, PostImageType.JPEG))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
    }
}
