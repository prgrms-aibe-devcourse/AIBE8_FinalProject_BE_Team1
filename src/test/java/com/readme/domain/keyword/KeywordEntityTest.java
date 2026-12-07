package com.readme.domain.keyword;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.news.Category;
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
    void 키워드를_저장하면_공백을_지운_소문자로_조회된다() {
        Keyword keyword = new Keyword("Open AI", KeywordType.COLLECT, Category.AI);
        keyword.addAlias("Chat GPT");
        Keyword saved = keywordRepository.save(keyword);
        flushAndClear();

        Keyword found = keywordRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getWord()).isEqualTo("openai");
        assertThat(found.getType()).isEqualTo(KeywordType.COLLECT);
        assertThat(found.getCategory()).isEqualTo(Category.AI);
        assertThat(found.getAliases()).containsExactly("chatgpt");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 카테고리가_기타면_키워드를_만들_수_없다() {
        assertThatThrownBy(() -> new Keyword("openai", KeywordType.COLLECT, Category.ETC))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION);
    }

    @Test
    void 정리한_단어가_같으면_두_번_저장되지_않는다() {
        keywordRepository.saveAndFlush(new Keyword("OpenAI", KeywordType.COLLECT, Category.AI));

        assertThatThrownBy(() -> keywordRepository.saveAndFlush(new Keyword("open ai", KeywordType.MATCH, Category.AI)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 같은_별칭은_다른_키워드에도_두_번_저장되지_않는다() {
        Keyword first = new Keyword("openai", KeywordType.COLLECT, Category.AI);
        first.addAlias("gpt");
        keywordRepository.saveAndFlush(first);

        Keyword second = new Keyword("chatgpt", KeywordType.MATCH, Category.AI);
        second.addAlias("GPT");

        assertThatThrownBy(() -> keywordRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 키워드_전체를_별칭과_함께_쿼리_한_번에_가져온다() {
        Keyword openai = new Keyword("openai", KeywordType.COLLECT, Category.AI);
        openai.addAlias("오픈에이아이");
        openai.addAlias("chatgpt");
        Keyword nvidia = new Keyword("nvidia", KeywordType.COLLECT, Category.BIGTECH);
        nvidia.addAlias("엔비디아");
        keywordRepository.saveAll(List.of(openai, nvidia));
        flushAndClear();
        Statistics statistics = statistics();
        statistics.clear();

        List<Keyword> keywords = keywordRepository.findAllWithAliases();
        int aliasCount = keywords.stream().mapToInt(k -> k.getAliases().size()).sum();

        assertThat(keywords).extracting(Keyword::getWord).contains("openai", "nvidia");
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
