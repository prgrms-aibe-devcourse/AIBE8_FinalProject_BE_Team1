package com.readme.domain.keyword.service;

import static com.readme.domain.news.entity.Category.AI;
import static com.readme.domain.news.entity.Category.BIGTECH;
import static com.readme.domain.news.entity.Category.STARTUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.entity.KeywordType;
import com.readme.domain.news.entity.Category;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class KeywordMatcherTest {

    private static final long AI_ID = 1L;
    private static final long OPENAI_ID = 2L;
    private static final long HYNIX_ID = 3L;
    private static final long INVESTMENT_ID = 4L;
    private static final long HYUNDAI_ID = 5L;

    private final KeywordMatcher matcher = new KeywordMatcher(List.of(
            keyword(AI_ID, "AI", KeywordType.COLLECT, AI),
            keyword(OPENAI_ID, "오픈AI", KeywordType.COLLECT, AI, "OpenAI"),
            keyword(HYNIX_ID, "SK하이닉스", KeywordType.COLLECT, BIGTECH, "하이닉스", "SK hynix"),
            keyword(INVESTMENT_ID, "투자 유치", KeywordType.COLLECT, STARTUP),
            keyword(HYUNDAI_ID, "현대차", KeywordType.MATCH, BIGTECH, "현대자동차")));

    @Test
    void 투자_유치처럼_띄어_쓴_기사도_투자유치에_걸린다() {
        KeywordMatchResult result = matcher.match("핀테크 기업 100억 투자 유치", null);

        assertThat(result.keywordIds()).containsExactly(INVESTMENT_ID);
        assertThat(result.categories()).containsExactly(STARTUP);
    }

    @Test
    void SK_hynix로_쓴_영어_기사도_SK하이닉스에_걸린다() {
        KeywordMatchResult result = matcher.match("SK hynix posts record profit", null);

        assertThat(result.keywordIds()).containsExactly(HYNIX_ID);
    }

    @Test
    void AI가처럼_조사가_붙어도_AI에_걸린다() {
        KeywordMatchResult result = matcher.match("AI가 바꾸는 업무 방식", null);

        assertThat(result.keywordIds()).containsExactly(AI_ID);
    }

    @Test
    void 오픈AI_기사에는_오픈AI와_AI가_둘_다_걸린다() {
        KeywordMatchResult result = matcher.match("오픈AI, 새 모델 공개", null);

        assertThat(result.keywordIds()).containsExactlyInAnyOrder(OPENAI_ID, AI_ID);
    }

    @Test
    void SAID_안의_ai는_걸리지_않는다() {
        KeywordMatchResult result = matcher.match("Apple said it will ship next year", null);

        assertThat(result.keywordIds()).isEmpty();
        assertThat(result.categories()).isEmpty();
    }

    @Test
    void 대조용_키워드만_걸린_기사도_그_카테고리에_들어간다() {
        KeywordMatchResult result = matcher.match("현대차, 미국 공장 증설", null);

        assertThat(result.keywordIds()).containsExactly(HYUNDAI_ID);
        assertThat(result.categories()).containsExactly(BIGTECH);
    }

    @Test
    void 수집_키워드가_없는_기사는_이투데이_통과_대상이_아니다() {
        KeywordMatchResult matchOnly = matcher.match("현대차, 미국 공장 증설", null);
        KeywordMatchResult withCollect = matcher.match("현대차, 미국 공장에 AI 도입", null);

        assertThat(matchOnly.hasCollectKeyword()).isFalse();
        assertThat(withCollect.hasCollectKeyword()).isTrue();
    }

    @Test
    void 별칭이_다른_키워드의_단어와_같으면_시작에_실패한다() {
        List<Keyword> keywords = List.of(
                keyword(AI_ID, "AI", KeywordType.COLLECT, AI),
                keyword(OPENAI_ID, "오픈AI", KeywordType.COLLECT, AI, "AI"));

        assertThatThrownBy(() -> new KeywordMatcher(keywords))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.KEYWORD_TERM_DUPLICATED_EXCEPTION);
    }

    private static Keyword keyword(long id, String word, KeywordType type, Category category, String... aliases) {
        Keyword keyword = new Keyword(word, type, category);
        ReflectionTestUtils.setField(keyword, "id", id);
        for (String alias : aliases) {
            keyword.addAlias(alias);
        }
        return keyword;
    }
}
