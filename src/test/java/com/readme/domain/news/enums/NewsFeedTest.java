package com.readme.domain.news.enums;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NewsFeedTest {

    private static final KeywordMatchResult NO_MATCH = new KeywordMatchResult(Set.of(), Set.of(), false);
    private static final KeywordMatchResult MATCH_ONLY =
            new KeywordMatchResult(Set.of(1L), Set.of(Category.BIGTECH), false);
    private static final KeywordMatchResult COLLECT_MATCH =
            new KeywordMatchResult(Set.of(2L), Set.of(Category.AI), true);

    @Test
    void 이투데이는_수집_키워드가_걸린_글만_뉴스가_된다() {
        assertThat(NewsFeed.ETODAY.canBecomeNews(COLLECT_MATCH)).isTrue();
        assertThat(NewsFeed.ETODAY.canBecomeNews(MATCH_ONLY)).isFalse();
        assertThat(NewsFeed.ETODAY.canBecomeNews(NO_MATCH)).isFalse();
    }

    @Test
    void TechCrunch는_키워드가_없어도_뉴스가_된다() {
        assertThat(NewsFeed.TECHCRUNCH.canBecomeNews(NO_MATCH)).isTrue();
    }

    @Test
    void 키워드가_걸리면_걸린_카테고리를_쓴다() {
        assertThat(NewsFeed.TECHCRUNCH.toCategories(MATCH_ONLY)).containsExactly(Category.BIGTECH);
    }

    @Test
    void 어느_키워드에도_안_걸린_TechCrunch_글은_기타에_들어간다() {
        assertThat(NewsFeed.TECHCRUNCH.toCategories(NO_MATCH)).containsExactly(Category.ETC);
    }

    @Test
    void 이투데이는_구간_0이고_TechCrunch는_구간_1이다() {
        assertThat(NewsFeed.sectionOf("etoday.co.kr")).isZero();
        assertThat(NewsFeed.sectionOf("techcrunch.com")).isEqualTo(1);
    }
}
