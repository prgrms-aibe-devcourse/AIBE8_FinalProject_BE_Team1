package com.readme.domain.keyword.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.news.enums.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class KeywordServiceTest {

    @Autowired
    private KeywordService keywordService;

    @Test
    void 카테고리의_수집_키워드_원래_표기만_꺼낸다() {
        assertThat(keywordService.findCollectWords(Category.BIGTECH))
                .containsExactly("삼성전자", "SK하이닉스", "네이버", "카카오", "엔비디아");
    }

    @Test
    void 대조용_키워드는_꺼내지_않는다() {
        assertThat(keywordService.findCollectWords(Category.AI)).doesNotContain("앤트로픽");
    }

    @Test
    void 수집_키워드가_없는_카테고리는_빈_목록() {
        assertThat(keywordService.findCollectWords(Category.ETC)).isEmpty();
    }
}
