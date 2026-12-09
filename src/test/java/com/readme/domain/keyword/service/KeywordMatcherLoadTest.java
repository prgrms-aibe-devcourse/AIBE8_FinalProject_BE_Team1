package com.readme.domain.keyword.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.repository.KeywordRepository;
import com.readme.domain.news.entity.Category;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class KeywordMatcherLoadTest {

    @Autowired
    private KeywordService keywordService;

    @Autowired
    private KeywordRepository keywordRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 앱이_뜨면_시드_키워드로_만든_매처가_메모리에_올라가_있다() {
        KeywordMatchResult result = keywordService.match("오픈AI, 새 모델 공개", null);

        assertThat(result.categories()).containsExactly(Category.AI);
        assertThat(result.hasCollectKeyword()).isTrue();
    }

    @Test
    void DB에_별칭이_다른_키워드의_단어와_같으면_매처를_올리지_못한다() {
        Keyword openai = keywordRepository.findAllWithAliases().stream()
                .filter(keyword -> keyword.getNormalizedWord().equals("오픈ai"))
                .findFirst()
                .orElseThrow();
        openai.addAlias("AI");
        entityManager.flush();
        entityManager.clear();

        assertThatThrownBy(() -> keywordService.loadMatcher())
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.KEYWORD_TERM_DUPLICATED_EXCEPTION);
    }
}
