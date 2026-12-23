package grep.teum.domain.news.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class PublisherGradePropertiesTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(PropertiesConfig.class);

    @Test
    void application_yml의_등급표를_읽어_도메인의_등급을_준다() {
        runner.withInitializer(new ConfigDataApplicationContextInitializer()).run(context -> {
            PublisherGradeProperties properties = context.getBean(PublisherGradeProperties.class);

            assertThat(properties.gradeOf("it.chosun.com")).isEqualTo(1);
            assertThat(properties.gradeOf("news1.kr")).isEqualTo(2);
            assertThat(properties.gradeOf("biz.chosun.com")).isEqualTo(3);
            assertThat(properties.gradeOf("chosun.com")).isEqualTo(2);
            assertThat(properties.isGraded("it.chosun.com")).isTrue();
        });
    }

    @Test
    void application_yml의_쉼표_뒤_공백은_도메인에_붙지_않는다() {
        runner.withInitializer(new ConfigDataApplicationContextInitializer()).run(context -> {
            PublisherGradeProperties properties = context.getBean(PublisherGradeProperties.class);
            List<String> allDomains = properties.publisherGrades().values().stream()
                    .flatMap(List::stream)
                    .toList();

            assertThat(allDomains)
                    .isNotEmpty()
                    .allSatisfy(domain ->
                            assertThat(domain).isEqualTo(domain.strip()).isNotBlank());
            assertThat(properties.gradeOf("ddaily.co.kr")).isEqualTo(1);
            assertThat(properties.gradeOf("queen.co.kr")).isEqualTo(3);
        });
    }

    @Test
    void 등급표에_없는_도메인은_4등급이다() {
        runner.withInitializer(new ConfigDataApplicationContextInitializer()).run(context -> {
            PublisherGradeProperties properties = context.getBean(PublisherGradeProperties.class);

            assertThat(properties.gradeOf("reuters.com")).isEqualTo(PublisherGradeProperties.UNKNOWN_GRADE);
            assertThat(properties.gradeOf("www.it.chosun.com")).isEqualTo(4);
            assertThat(properties.isGraded("reuters.com")).isFalse();
        });
    }

    @Test
    void 같은_도메인이_두_등급에_있으면_시작이_실패한다() {
        runner.withPropertyValues(
                        "teum.news.publisher-grades.1=a.com, b.com", "teum.news.publisher-grades.2=c.com, a.com")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(BusinessException.class)
                            .extracting("errorCode")
                            .isEqualTo(ErrorCode.NEWS_PUBLISHER_GRADE_DUPLICATED_EXCEPTION);
                });
    }

    @Configuration
    @EnableConfigurationProperties(PublisherGradeProperties.class)
    static class PropertiesConfig {}
}
