package com.readme.domain.keyword.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.keyword.repository.KeywordRepository;
import com.readme.domain.keyword.repository.SubscriptionRepository;
import com.readme.domain.news.enums.Category;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class SubscriptionEntityTest {

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private KeywordRepository keywordRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 구독을_저장하면_회원과_키워드로_조회된다() {
        Keyword keyword = keywordRepository.save(keyword("testword"));
        Subscription saved = subscriptionRepository.save(new Subscription(1L, keyword));
        entityManager.flush();
        entityManager.clear();

        Subscription found = subscriptionRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getMemberId()).isEqualTo(1L);
        assertThat(found.getKeyword().getNormalizedWord()).isEqualTo("testword");
        assertThat(found.getCreatedAt()).isNotNull();
    }

    @Test
    void 다른_회원은_같은_키워드를_구독할_수_있다() {
        Keyword keyword = keywordRepository.save(keyword("testword"));
        subscriptionRepository.saveAndFlush(new Subscription(1L, keyword));

        Subscription other = subscriptionRepository.saveAndFlush(new Subscription(2L, keyword));

        assertThat(other.getId()).isNotNull();
    }

    @Test
    void 같은_회원은_같은_키워드를_두_번_구독할_수_없다() {
        Keyword keyword = keywordRepository.save(keyword("testword"));
        subscriptionRepository.saveAndFlush(new Subscription(1L, keyword));

        assertThatThrownBy(() -> subscriptionRepository.saveAndFlush(new Subscription(1L, keyword)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Keyword keyword(String word) {
        return new Keyword(word, KeywordType.COLLECT, Category.AI);
    }
}
