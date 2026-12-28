package grep.teum.domain.community.service;

import org.springframework.boot.context.properties.ConfigurationProperties;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.regions.Region;

/**
 * 사진을 저장하고 검사할 AWS 설정. awsProfile은 내 컴퓨터에서만 쓰고, 배포 서버는 비워서 서버의 IAM 역할을 쓴다.
 */
@ConfigurationProperties(prefix = "teum.community.image")
public record PostImageProperties(Region region, String bucket, String awsProfile) {

    AwsCredentialsProvider credentialsProvider() {
        return awsProfile == null
                ? DefaultCredentialsProvider.builder().build()
                : ProfileCredentialsProvider.create(awsProfile);
    }
}
