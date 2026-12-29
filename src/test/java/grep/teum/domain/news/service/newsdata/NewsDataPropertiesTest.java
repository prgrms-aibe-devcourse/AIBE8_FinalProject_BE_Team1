package grep.teum.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.news.dto.newsdata.NewsDataQuery;
import grep.teum.domain.news.enums.Category;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
                    assertThat(properties.newsDataCategoryOf(Category.DEV)).contains("technology,science,business");
                    assertThat(properties.newsDataCategoryOf(Category.SECURITY)).contains("technology,crime");
                    assertThat(properties.newsDataCategoryOf(Category.BIGTECH)).contains("business,technology");
                    assertThat(properties.newsDataCategoryOf(Category.STARTUP)).contains("business");
                    assertThat(properties.newsDataCategoryOf(Category.ETC)).isEmpty();
                });
    }

    @ParameterizedTest
    @EnumSource(value = Category.class, mode = EnumSource.Mode.EXCLUDE, names = "ETC")
    void application_yml의_검색어는_카테고리마다_100자_이하다(Category category) {
        contextRunner
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> {
                    List<String> titleWords =
                            context.getBean(NewsDataProperties.class).titleWordsOf(category);

                    NewsDataQuery query = NewsDataQuery.of("technology", "ko", titleWords, LocalDateTime.now());

                    assertThat(titleWords).isNotEmpty().doesNotContain("");
                    assertThat(query.titleKeywords()).hasSizeLessThanOrEqualTo(100);
                });
    }

    @Test
    void application_yml의_검색어를_쉼표로_나눠_읽는다() {
        contextRunner
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> assertThat(
                                context.getBean(NewsDataProperties.class).titleWordsOf(Category.SECURITY))
                        .containsExactly("해킹", "랜섬웨어", "취약점", "정보 유출", "개인정보", "악성코드", "사이버 공격", "정보보호"));
    }

    @Test
    void ETC를_뺀_카테고리_중_검색어가_없거나_비어_있으면_시작이_실패한다() {
        contextRunner
                .withPropertyValues(
                        "teum.newsdata.language=ko",
                        "teum.newsdata.categories.AI=technology",
                        "teum.newsdata.categories.DEV=technology",
                        "teum.newsdata.categories.SECURITY=technology",
                        "teum.newsdata.categories.BIGTECH=business",
                        "teum.newsdata.categories.STARTUP=business",
                        "teum.newsdata.title-words.AI=LLM",
                        "teum.newsdata.title-words.DEV=",
                        "teum.newsdata.title-words.SECURITY=해킹",
                        "teum.newsdata.title-words.BIGTECH=구글")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .rootCause()
                            .isInstanceOf(BusinessException.class)
                            .extracting("errorCode", "errors")
                            .containsExactly(
                                    ErrorCode.NEWSDATA_CATEGORY_NOT_CONFIGURED_EXCEPTION,
                                    Map.of("titleWords", "DEV,STARTUP"));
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
