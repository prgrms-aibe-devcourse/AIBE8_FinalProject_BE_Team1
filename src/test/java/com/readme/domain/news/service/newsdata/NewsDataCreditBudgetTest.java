package com.readme.domain.news.service.newsdata;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.news.enums.NewsDataStopReason;
import org.junit.jupiter.api.Test;

class NewsDataCreditBudgetTest {

    private final NewsDataCreditBudget budget = new NewsDataCreditBudget();

    @Test
    void 처음에는_멈출_이유가_없다() {
        assertThat(budget.checkBeforeRequest()).isEmpty();
    }

    @Test
    void 카테고리에서_20크레딧을_쓰면_카테고리_크레딧_소진이다() {
        useTimes(19);
        assertThat(budget.checkBeforeRequest()).isEmpty();

        budget.use();

        assertThat(budget.checkBeforeRequest()).contains(NewsDataStopReason.CATEGORY_CREDIT_EXHAUSTED);
    }

    @Test
    void 다음_카테고리로_넘어가면_다시_요청할_수_있다() {
        useTimes(20);

        budget.startNextCategory();

        assertThat(budget.checkBeforeRequest()).isEmpty();
    }

    @Test
    void 카테고리를_바꿔_가며_합계_100크레딧을_쓰면_회차_크레딧_소진이다() {
        for (int category = 0; category < 10; category++) {
            budget.startNextCategory();
            useTimes(10);
        }

        assertThat(budget.checkBeforeRequest()).contains(NewsDataStopReason.RUN_CREDIT_EXHAUSTED);
    }

    @Test
    void 회차와_카테고리가_둘_다_한도면_회차_크레딧_소진이_먼저다() {
        for (int category = 0; category < 5; category++) {
            budget.startNextCategory();
            useTimes(20);
        }

        assertThat(budget.checkBeforeRequest()).contains(NewsDataStopReason.RUN_CREDIT_EXHAUSTED);
    }

    @Test
    void 카테고리에서_쓴_크레딧을_세고_다음_카테고리로_넘어가면_0이다() {
        useTimes(3);
        assertThat(budget.categoryUsed()).isEqualTo(3);

        budget.startNextCategory();

        assertThat(budget.categoryUsed()).isZero();
    }

    private void useTimes(int times) {
        for (int i = 0; i < times; i++) {
            budget.use();
        }
    }
}
