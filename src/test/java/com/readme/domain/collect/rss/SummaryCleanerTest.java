package com.readme.domain.collect.rss;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SummaryCleanerTest {

    // 우아한형제들 기술블로그 피드 (2026-12-09 수집) description 원문
    private static final String WOOWAHAN = """
            <p>‘주문하기’ 버튼을 누르고 나면 생각보다 많은 것을 기다리게 됩니다. 가게가 주문을 확인하고, 음식이 완성되고, \
            라이더가 배정되어 문 앞에 도착하기까지. 올해 우아콘은 그 사이사이의 작은 멈춤을 기술로 하나씩 없애 가는 이야기를 \
            나누는 시간이었습니다. 일곱 번째 우아콘이 [&#8230;]</p>
            The post <a href="https://techblog.woowahan.com/29098/">멈추지 않는 도시를 만드는 기술, WOOWACON 2026</a> \
            first appeared on <a href="https://techblog.woowahan.com">우아한형제들 기술블로그</a>.""";

    // 이투데이 전체 뉴스 피드 (2026-12-09 수집) description 원문
    private static final String ETODAY = "S&amp;P, 반도체·방산·조선 긍정적…석화·전기차 배터리·철... ";

    // GeekNews 피드 (2026-12-09 수집) description 원문 일부
    private static final String GEEKNEWS = "<div><ul><li>삶을 소중히 여기겠다는 다짐은 큰 충격 뒤에도 쉽게 사라짐</li>"
            + "<li><strong>망각과 재학습</strong>은 반드시 실패만은 아닐 수 있음</li></ul></div>";

    // 인프랩 기술블로그 피드 (2026-12-19 수집) "카드 롤링 애니메이션 최적화 삽질기" content:encoded 원문 앞부분
    private static final String INFLAB_CONTENT = """
            <p>안녕하세요. 인프랩 프론트엔드 개발자 퍼즈입니다.</p>
            <p>혹시 최근 인프런 메인페이지가 달라진 것을 눈치채셨나요? 강의 목록이 전부였던 첫 화면에 인기 강의, 로드맵, \
            학습자 활동 같은 섹션이 더해졌습니다. 메인페이지를 “강의를 찾는 곳”에서 “인프런의 콘텐츠를 보여주는 곳”으로 \
            바꾸는 개편이 있었기 때문입니다.</p>
            <p>그렇게 추가된 섹션 중에 유독 기억에 남는 것이 하나 있습니다. 동료 학습자들의 실시간 활동을 카드로 보여주는 \
            <strong>“지금 인프런에서”</strong> 섹션인데요.</p>""";

    @Test
    void 태그를_지우고_엔티티를_글자로_바꾸고_출처_안내_문장을_지운다() {
        String result = SummaryCleaner.clean(WOOWAHAN, null);

        assertThat(result).startsWith("‘주문하기’ 버튼을").endsWith("일곱 번째 우아콘이 […]");
        assertThat(result).doesNotContain("<p>", "&#8230;", "The post", "first appeared on");
    }

    @Test
    void 출처_최대_길이를_넘으면_말줄임표까지_합쳐_그_길이로_자른다() {
        String result = SummaryCleaner.clean(WOOWAHAN, 150);

        assertThat(result.codePointCount(0, result.length())).isEqualTo(150);
        assertThat(result).endsWith("…").doesNotContain("The post");
    }

    @Test
    void 이름_엔티티를_글자로_바꾸고_최대_길이보다_짧으면_그대로_둔다() {
        assertThat(SummaryCleaner.clean(ETODAY, 150)).isEqualTo("S&P, 반도체·방산·조선 긍정적…석화·전기차 배터리·철...");
    }

    @Test
    void 목록_항목_사이에_공백을_넣는다() {
        assertThat(SummaryCleaner.clean(GEEKNEWS, 150))
                .isEqualTo("삶을 소중히 여기겠다는 다짐은 큰 충격 뒤에도 쉽게 사라짐 망각과 재학습은 반드시 실패만은 아닐 수 있음");
    }

    @Test
    void 최대_길이가_NULL이면_요약_칸_길이에서만_자른다() {
        String shortText = "가".repeat(300);
        String longText = "가".repeat(1500);

        assertThat(SummaryCleaner.clean(shortText, null)).isEqualTo(shortText);
        assertThat(SummaryCleaner.clean(longText, null)).isEqualTo("가".repeat(999) + "…");
    }

    @Test
    void 자르는_위치에_이모지가_걸려도_글자가_깨지지_않는다() {
        String result = SummaryCleaner.clean("가".repeat(8) + "😀😀😀", 10);

        assertThat(result).isEqualTo("가".repeat(8) + "😀…");
    }

    @Test
    void 남은_글자가_없거나_말줄임표만_남으면_null을_돌려준다() {
        assertThat(SummaryCleaner.clean(null, 150)).isNull();
        assertThat(SummaryCleaner.clean("   ", 150)).isNull();
        assertThat(SummaryCleaner.clean("<p><br></p>", 150)).isNull();
        assertThat(SummaryCleaner.clean("<p>&#8230;</p>", 150)).isNull();
    }

    @Test
    void 요약_중간의_The_post_문장은_지우지_않는다() {
        String text = "The post office opened today. 새 우체국이 문을 열었다.";

        assertThat(SummaryCleaner.clean(text, 150)).isEqualTo(text);
    }

    @Test
    void 요약이_말줄임표뿐이면_본문으로_요약을_만든다() {
        // given
        String summary = "…";

        // when
        String result = SummaryCleaner.clean(summary, INFLAB_CONTENT, 150);

        // then
        assertThat(result).startsWith("안녕하세요. 인프랩 프론트엔드 개발자 퍼즈입니다. 혹시 최근").endsWith("…");
        assertThat(result.codePointCount(0, result.length())).isEqualTo(150);
        assertThat(result).doesNotContain("<p>", "<strong>");
    }

    @Test
    void 요약이_null이면_본문으로_요약을_만든다() {
        // given
        String content = "<p>아톰 본문</p>";

        // when
        String result = SummaryCleaner.clean(null, content, 150);

        // then
        assertThat(result).isEqualTo("아톰 본문");
    }

    @Test
    void 요약과_본문이_모두_비면_null을_돌려준다() {
        // given
        String summary = "…";
        String content = "<p><br></p>";

        // when
        String result = SummaryCleaner.clean(summary, content, 150);

        // then
        assertThat(result).isNull();
        assertThat(SummaryCleaner.clean(null, null, 150)).isNull();
    }
}
