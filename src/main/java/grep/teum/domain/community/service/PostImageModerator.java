package grep.teum.domain.community.service;

import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.rekognition.RekognitionClient;
import software.amazon.awssdk.services.rekognition.model.ImageTooLargeException;
import software.amazon.awssdk.services.rekognition.model.InvalidImageFormatException;
import software.amazon.awssdk.services.rekognition.model.InvalidParameterException;
import software.amazon.awssdk.services.rekognition.model.ModerationLabel;

/**
 * AWS Rekognition으로 음란 사진인지 검사한다. 한 장마다 요금이 붙는다.
 */
@Slf4j
@Component
public class PostImageModerator {

    // 노출과 성행위가 모두 들어 있는 가장 큰 분류. 수영복, 폭력, 술 같은 다른 분류는 막지 않는다
    private static final String ADULT_LABEL = "Explicit";
    // 음란물일 확률이 50% 이상이면 막는다. 더 낮추면 정상 사진이 많이 걸린다고 AWS 문서가 안내한다
    private static final float MIN_CONFIDENCE = 50F;
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final RekognitionClient rekognitionClient;

    public PostImageModerator(PostImageProperties properties) {
        rekognitionClient = RekognitionClient.builder()
                .region(properties.region())
                .credentialsProvider(properties.credentialsProvider())
                .overrideConfiguration(config -> config.apiCallTimeout(TIMEOUT))
                .build();
    }

    // 검사하지 못하면 통과시키지 않고 예외를 던진다
    public boolean isAdult(byte[] file) {
        return detectLabels(file).stream().anyMatch(label -> ADULT_LABEL.equals(label.name()));
    }

    private List<ModerationLabel> detectLabels(byte[] file) {
        try {
            return rekognitionClient
                    .detectModerationLabels(request -> request.minConfidence(MIN_CONFIDENCE)
                            .image(image -> image.bytes(SdkBytes.fromByteArray(file))))
                    .moderationLabels();
        } catch (InvalidImageFormatException | ImageTooLargeException | InvalidParameterException e) {
            // 첫 바이트만 사진인 깨진 파일이거나, 가로세로가 너무 작거나 크다
            throw new BusinessException(ErrorCode.INVALID_POST_IMAGE_EXCEPTION);
        } catch (SdkException e) {
            log.error("Rekognition으로 사진을 검사하지 못했다", e);
            throw new BusinessException(ErrorCode.POST_IMAGE_UNAVAILABLE_EXCEPTION);
        }
    }
}
