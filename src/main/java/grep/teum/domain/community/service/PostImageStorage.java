package grep.teum.domain.community.service;

import grep.teum.domain.community.enums.PostImageType;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * 사진 파일을 S3에 저장하고 지운다. 버킷은 공개하지 않고, 볼 때마다 잠깐만 열리는 주소를 만든다.
 */
@Slf4j
@Component
@EnableConfigurationProperties(PostImageProperties.class)
public class PostImageStorage {

    private static final Duration URL_EXPIRATION = Duration.ofHours(1);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final String bucket;
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    public PostImageStorage(PostImageProperties properties) {
        bucket = properties.bucket();
        s3Client = S3Client.builder()
                .region(properties.region())
                .credentialsProvider(properties.credentialsProvider())
                .overrideConfiguration(config -> config.apiCallTimeout(TIMEOUT))
                .build();
        s3Presigner = S3Presigner.builder()
                .region(properties.region())
                .credentialsProvider(properties.credentialsProvider())
                .build();
    }

    public void save(String key, byte[] file, PostImageType type) {
        try {
            s3Client.putObject(
                    request -> request.bucket(bucket).key(key).contentType(type.getContentType()),
                    RequestBody.fromBytes(file));
        } catch (SdkException e) {
            log.error("사진을 S3에 저장하지 못했다 bucket={} key={}", bucket, key, e);
            throw new BusinessException(ErrorCode.POST_IMAGE_UNAVAILABLE_EXCEPTION);
        }
    }

    // 없는 파일을 지워도 실패하지 않는다
    public void delete(String key) {
        s3Client.deleteObject(request -> request.bucket(bucket).key(key));
    }

    // S3에 요청하지 않고 서명만 계산한다
    public String createUrl(String key) {
        return s3Presigner
                .presignGetObject(presign -> presign.signatureDuration(URL_EXPIRATION)
                        .getObjectRequest(request -> request.bucket(bucket).key(key)))
                .url()
                .toString();
    }
}
