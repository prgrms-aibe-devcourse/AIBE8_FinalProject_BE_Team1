package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.news.enums.Category;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class NewsDataPropertiesTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner().withUserConfiguration(PropertiesConfig.class);

    @Test
    void application_yml의_분류값이_카테고리별로_읽힌다() {
        contextRunner
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    NewsDataProperties properties = context.getBean(NewsDataProperties.class);

                    assertThat(properties.language()).isEqualTo("ko");
                    assertThat(properties.newsDataCategoryOf(Category.AI)).contains("technology,science");
                    assertThat(properties.newsDataCategoryOf(Category.DEV)).contains("technology");
                    assertThat(properties.newsDataCategoryOf(Category.SECURITY)).contains("technology,crime");
                    assertThat(properties.newsDataCategoryOf(Category.BIGTECH)).contains("business,technology");
                    assertThat(properties.newsDataCategoryOf(Category.STARTUP)).contains("business");
                    assertThat(properties.newsDataCategoryOf(Category.ETC)).isEmpty();
                });
    }

    @Test
    void ETC를_뺀_카테고리_중_설정이_빠지면_시작이_실패한다() {
        contextRunner
                .withPropertyValues(
                        "teum.newsdata.language=ko",
                        "teum.newsdata.categories.AI=technology",
                        "teum.newsdata.categories.DEV=technology",
                        "teum.newsdata.categories.SECURITY=technology")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(BusinessException.class)
                            .extracting("errorCode", "errors")
                            .containsExactly(
                                    ErrorCode.NEWSDATA_CATEGORY_NOT_CONFIGURED_EXCEPTION,
                                    Map.of("categories", "BIGTECH,STARTUP"));
                });
    }

    @Test
    void 설정에_ETC가_들어_있으면_시작이_실패한다() {
        contextRunner
                .withPropertyValues(
                        "teum.newsdata.language=ko",
                        "teum.newsdata.categories.AI=technology",
                        "teum.newsdata.categories.DEV=technology",
                        "teum.newsdata.categories.SECURITY=technology",
                        "teum.newsdata.categories.BIGTECH=business",
                        "teum.newsdata.categories.STARTUP=business",
                        "teum.newsdata.categories.ETC=top")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(BusinessException.class)
                            .extracting("errorCode", "errors")
                            .containsExactly(
                                    ErrorCode.NEWSDATA_ETC_CATEGORY_CONFIGURED_EXCEPTION, Map.of("categories", "ETC"));
                });
    }

    @Configuration
    @EnableConfigurationProperties(NewsDataProperties.class)
    static class PropertiesConfig {}
}
