package grep.teum.domain.news.dto.newsdata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NewsDataQueryTest {

    private static final LocalDateTime FROM_DATE = LocalDateTime.of(2026, 12, 10, 17, 0);

    @Test
    void 키워드를_OR로_잇는다() {
        NewsDataQuery query = NewsDataQuery.of("business", "ko", List.of("삼성전자", "SK하이닉스", "네이버"), FROM_DATE);

        assertThat(query.titleKeywords()).isEqualTo("삼성전자 OR SK하이닉스 OR 네이버");
    }

    @Test
    void 띄어쓰기가_있는_키워드는_따옴표로_묶는다() {
        NewsDataQuery query = NewsDataQuery.of("business", "ko", List.of("스타트업", "투자 유치"), FROM_DATE);

        assertThat(query.titleKeywords()).isEqualTo("스타트업 OR \"투자 유치\"");
    }

    @Test
    void 정확히_100자면_통과한다() {
        String word = "가".repeat(NewsDataQuery.TITLE_KEYWORDS_MAX_LENGTH);

        assertThat(NewsDataQuery.of("business", "ko", List.of(word), FROM_DATE).titleKeywords())
                .hasSize(100);
    }

    @Test
    void 이은_문자열이_100자를_넘으면_자르지_않고_예외() {
        List<String> words = List.of("가".repeat(50), "나".repeat(47));

        assertThatThrownBy(() -> NewsDataQuery.of("business", "ko", words, FROM_DATE))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException exception = (BusinessException) e;
                    assertThat(exception.getErrorCode())
                            .isEqualTo(ErrorCode.NEWSDATA_TITLE_KEYWORDS_TOO_LONG_EXCEPTION);
                    assertThat(exception.getErrors()).isEqualTo(Map.of("category", "business", "length", "101"));
                });
    }
}
