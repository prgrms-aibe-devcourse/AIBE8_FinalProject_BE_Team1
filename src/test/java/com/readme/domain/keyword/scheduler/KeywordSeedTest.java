package com.readme.domain.keyword.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.keyword.dto.KeywordSeed;
import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.entity.KeywordType;
import com.readme.domain.keyword.repository.KeywordRepository;
import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.news.entity.Category;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class KeywordSeedTest {

    @Autowired
    private KeywordService keywordService;

    @Autowired
    private KeywordRepository keywordRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 앱이_뜨면_시드_키워드가_정리된_단어와_별칭으로_들어가_있다() {
        Keyword openai = findByWord("오픈ai");
        Keyword hynix = findByWord("sk하이닉스");

        assertThat(openai.getDisplayWord()).isEqualTo("오픈AI");
        assertThat(hynix.getDisplayWord()).isEqualTo("SK하이닉스");
        assertThat(openai.getType()).isEqualTo(KeywordType.COLLECT);
        assertThat(openai.getCategory()).isEqualTo(Category.AI);
        assertThat(openai.getAliases()).containsExactly("openai");
        assertThat(hynix.getAliases()).containsExactlyInAnyOrder("하이닉스", "skhynix");
        assertThat(findByWord("앤트로픽").getType()).isEqualTo(KeywordType.MATCH);
    }

    @Test
    void 시드를_다시_실행해도_키워드와_별칭이_늘지_않는다() {
        long keywordCount = keywordRepository.count();
        int aliasCount = aliasCount();

        keywordService.seed(KeywordSeeds.ALL);
        flushAndClear();

        assertThat(keywordRepository.count()).isEqualTo(keywordCount);
        assertThat(aliasCount()).isEqualTo(aliasCount);
    }

    @Test
    void 이미_있는_키워드에_새_별칭이_생기면_그_별칭만_추가된다() {
        keywordService.seed(List.of(KeywordSeed.collect(Category.DEV, "시드테스트", "seedtest")));
        flushAndClear();
        long keywordCount = keywordRepository.count();

        keywordService.seed(List.of(KeywordSeed.match(Category.AI, "시드 테스트", "SeedTest", "Seed Test 2")));
        flushAndClear();

        Keyword found = findByWord("시드테스트");
        assertThat(keywordRepository.count()).isEqualTo(keywordCount);
        assertThat(found.getType()).isEqualTo(KeywordType.COLLECT);
        assertThat(found.getCategory()).isEqualTo(Category.DEV);
        assertThat(found.getAliases()).containsExactlyInAnyOrder("seedtest", "seedtest2");
    }

    private Keyword findByWord(String word) {
        return keywordRepository.findAllWithAliases().stream()
                .filter(keyword -> keyword.getNormalizedWord().equals(word))
                .findFirst()
                .orElseThrow();
    }

    private int aliasCount() {
        return keywordRepository.findAllWithAliases().stream()
                .mapToInt(keyword -> keyword.getAliases().size())
                .sum();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
