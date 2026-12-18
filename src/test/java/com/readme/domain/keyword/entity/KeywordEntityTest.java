package com.readme.domain.keyword.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.keyword.repository.KeywordRepository;
import com.readme.domain.news.enums.Category;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional
class KeywordEntityTest {

    @Autowired
    private KeywordRepository keywordRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 키워드를_저장하면_원래_표기와_공백을_지운_소문자가_함께_조회된다() {
        Keyword keyword = new Keyword("  Test Word ", KeywordType.COLLECT, Category.AI);
        keyword.addAlias("Test Alias");
        Keyword saved = keywordRepository.save(keyword);
        flushAndClear();

        Keyword found = keywordRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getDisplayWord()).isEqualTo("Test Word");
        assertThat(found.getNormalizedWord()).isEqualTo("testword");
        assertThat(found.getType()).isEqualTo(KeywordType.COLLECT);
        assertThat(found.getCategory()).isEqualTo(Category.AI);
        assertThat(found.getAliases()).containsExactly("testalias");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 카테고리가_기타면_키워드를_만들_수_없다() {
        assertThatThrownBy(() -> new Keyword("testword", KeywordType.COLLECT, Category.ETC))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION);
    }

    @Test
    void 정리한_단어가_같으면_두_번_저장되지_않는다() {
        keywordRepository.saveAndFlush(new Keyword("TestWord", KeywordType.COLLECT, Category.AI));

        assertThatThrownBy(
                        () -> keywordRepository.saveAndFlush(new Keyword("test word", KeywordType.MATCH, Category.AI)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 같은_별칭은_다른_키워드에도_두_번_저장되지_않는다() {
        Keyword first = new Keyword("testword", KeywordType.COLLECT, Category.AI);
        first.addAlias("testgpt");
        keywordRepository.saveAndFlush(first);

        Keyword second = new Keyword("testalias", KeywordType.MATCH, Category.AI);
        second.addAlias("TESTGPT");

        assertThatThrownBy(() -> keywordRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 키워드_전체를_별칭과_함께_쿼리_한_번에_가져온다() {
        Keyword first = new Keyword("testword", KeywordType.COLLECT, Category.AI);
        first.addAlias("테스트별칭");
        first.addAlias("testalias");
        Keyword second = new Keyword("testword2", KeywordType.COLLECT, Category.BIGTECH);
        second.addAlias("테스트별칭2");
        keywordRepository.saveAll(List.of(first, second));
        flushAndClear();
        Statistics statistics = statistics();
        statistics.clear();

        List<Keyword> keywords = keywordRepository.findAllWithAliases();
        int aliasCount = keywords.stream().mapToInt(k -> k.getAliases().size()).sum();

        assertThat(keywords).extracting(Keyword::getNormalizedWord).contains("testword", "testword2");
        assertThat(aliasCount).isGreaterThanOrEqualTo(3);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    private Statistics statistics() {
        return entityManager
                .getEntityManagerFactory()
                .unwrap(SessionFactory.class)
                .getStatistics();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
