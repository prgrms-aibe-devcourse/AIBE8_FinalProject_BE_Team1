package grep.teum.domain.community.service;

import grep.teum.domain.community.dto.OpenAiModerationResponse;
import grep.teum.domain.community.enums.PostImageType;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * OpenAI Moderation API로 음란 사진인지 검사한다. 무료이고, 키마다 분당·하루 횟수 한도가 있다.
 */
@Slf4j
@Component
public class PostImageModerator {

    static final String URL = "https://api.openai.com/v1/moderations";
    private static final String MODEL = "omni-moderation-latest";

    private final RestClient restClient;

    public PostImageModerator(RestClient.Builder restClientBuilder, @Value("${OPENAI_API_KEY:}") String apiKey) {
        this.restClient = restClientBuilder
                .defaultHeaders(headers -> headers.setBearerAuth(apiKey))
                .build();
    }

    // 성적인 사진만 막는다. 폭력 같은 다른 분류는 막지 않는다. 검사하지 못하면 통과시키지 않고 예외를 던진다
    public boolean isAdult(byte[] file, PostImageType type) {
        OpenAiModerationResponse response = call(file, type);
        if (response == null
                || response.results() == null
                || response.results().isEmpty()
                || response.results().getFirst().categories() == null
                || response.results().getFirst().categories().sexual() == null) {
            log.error("OpenAI 사진 검사 응답에 결과가 없다");
            throw new BusinessException(ErrorCode.POST_IMAGE_UNAVAILABLE_EXCEPTION);
        }
        return response.results().getFirst().categories().sexual();
    }

    private OpenAiModerationResponse call(byte[] file, PostImageType type) {
        String dataUrl = "data:%s;base64,%s"
                .formatted(type.getContentType(), Base64.getEncoder().encodeToString(file));
        try {
            return restClient
                    .post()
                    .uri(URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "model",
                            MODEL,
                            "input",
                            List.of(Map.of("type", "image_url", "image_url", Map.of("url", dataUrl)))))
                    .retrieve()
                    .body(OpenAiModerationResponse.class);
        } catch (HttpClientErrorException.BadRequest e) {
            // 첫 바이트만 사진인 깨진 파일이다
            log.warn("OpenAI가 읽지 못한 사진이다", e);
            throw new BusinessException(ErrorCode.INVALID_POST_IMAGE_EXCEPTION);
        } catch (RestClientException e) {
            log.error("OpenAI로 사진을 검사하지 못했다", e);
            throw new BusinessException(ErrorCode.POST_IMAGE_UNAVAILABLE_EXCEPTION);
        }
    }
}
