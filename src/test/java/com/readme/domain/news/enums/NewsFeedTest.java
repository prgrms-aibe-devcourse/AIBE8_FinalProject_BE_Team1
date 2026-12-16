package com.readme.domain.news.enums;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.keyword.dto.KeywordMatchResult;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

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

    @ParameterizedTest
    @CsvSource({
        "https://etoday.co.kr/news/1, ETODAY",
        "https://www.etoday.co.kr/news/view/2, ETODAY",
        "https://techcrunch.com/2026/12/16/ai/, TECHCRUNCH"
    })
    void 기사_링크의_호스트가_언론사_도메인과_같거나_하위_도메인이면_그_언론사다(String link, NewsFeed expected) {
        assertThat(NewsFeed.fromLink(link)).contains(expected);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "https://fakeetoday.co.kr/news/1",
                "https://example.com/1",
                "http://bad link",
                "etoday.co.kr/news/1"
            })
    void 언론사_도메인이_아니거나_링크가_없거나_형식이_틀리면_언론사가_없다(String link) {
        assertThat(NewsFeed.fromLink(link)).isEmpty();
    }

    @Test
    void 호스트는_소문자로_바꾼다() {
        assertThat(NewsFeed.hostOf("https://WWW.EToday.Co.Kr/news/1")).contains("www.etoday.co.kr");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"http://bad link", "etoday.co.kr/news/1"})
    void 링크가_없거나_형식이_틀리면_호스트가_없다(String link) {
        assertThat(NewsFeed.hostOf(link)).isEmpty();
    }
}
