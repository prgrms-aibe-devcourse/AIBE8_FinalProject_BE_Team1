package grep.teum.domain.news.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

class TitleNounExtractorTest {

    private static final TitleNounExtractor extractor = new TitleNounExtractor();

    @AfterAll
    static void closeExtractor() {
        extractor.close();
    }

    @Test
    void 기사_제목에서_명사_집합이_나온다() {
        assertThat(extractor.extract("현대차증권 해킹에 고객 1만9225명 정보 유출"))
                .containsExactlyInAnyOrder("현대차", "증권", "해킹", "고객", "정보", "유출");
    }

    @Test
    void 사전에_있는_복합_명사는_나뉘지_않는다() {
        assertThat(extractor.extract("삼성전자 반도체공장 증설")).contains("삼성전자").doesNotContain("삼성", "전자");
    }

    @Test
    void 사전에_없는_붙여_쓴_복합어는_사전_단어로_나뉜다() {
        assertThat(extractor.extract("현대차증권 해킹에 고객 1만9225명 정보 유출"))
                .contains("현대차", "증권")
                .doesNotContain("현대차증권");
    }

    @Test
    void 영어는_소문자로_나온다() {
        assertThat(extractor.extract("엔비디아 HBM 공급 확대")).contains("hbm").doesNotContain("HBM");
    }

    @Test
    void 한글에_붙은_영어는_따로_나온다() {
        assertThat(extractor.extract("오픈AI 신모델 공개")).containsExactlyInAnyOrder("오픈", "ai", "모델", "공개");
    }

    @Test
    void 앞에_붙은_말머리가_지워진다() {
        assertThat(extractor.extract("[2026 하반기 혁신상품 대상] 아이티원, 피지컬 AI 건설로봇"))
                .doesNotContain("하반기", "혁신상품", "혁신", "상품", "대상", "2026")
                .contains("피지컬", "ai", "건설", "로봇");
    }

    @Test
    void 같은_말머리의_다른_제품_제목끼리_말머리_명사가_겹치지_않는다() {
        Set<String> headerNouns = extractor.extract("2026 하반기 혁신상품 대상");
        Set<String> common =
                commonNouns("[2026 하반기 혁신상품 대상] 크리니티, AI Work OS '써팀'", "[2026 하반기 혁신상품 대상] 가온아이, AI 플랫폼 'KAON AI'");

        assertThat(headerNouns).isNotEmpty();
        assertThat(common).doesNotContainAnyElementsOf(headerNouns);
    }

    @Test
    void 뒤에_붙은_꼬리표가_지워진다() {
        assertThat(extractor.extract("美은행들, AI 실수 보장 보험까지 등장[人＆AI, 법 앞에 서다]"))
                .isEqualTo(extractor.extract("美은행들, AI 실수 보장 보험까지 등장"));
        assertThat(extractor.extract("카카오 실적 개선 전망【증권가 리포트】")).doesNotContain("증권가", "리포트");
    }

    @Test
    void 숫자와_한_글자가_빠진다() {
        Set<String> nouns = extractor.extract("현대차증권 해킹에 고객 1만9225명 정보 유출");

        assertThat(nouns).doesNotContain("1", "1만9225", "9225", "만", "명");
        assertThat(nouns).allSatisfy(noun -> assertThat(noun).hasSizeGreaterThanOrEqualTo(2));
    }

    @Test
    void 두_글자_이상인_동사와_형용사_조각은_길이가_아니라_품사_필터로_빠진다() {
        assertThat(extractor.extract("삼성전자가 SK하이닉스 앞설 것…HBM 판도 바뀌나"))
                .doesNotContain("앞설", "바뀌")
                .contains("hbm", "판도");
        assertThat(extractor.extract("AI 반도체 수요 놀라운 성장")).doesNotContain("놀라운").contains("ai", "성장");
    }

    @Test
    void 의존_명사가_빠진다() {
        assertThat(extractor.extract("할 수 있는 것은 다 했다는 정부")).containsExactly("정부");
    }

    @Test
    void 불용어가_빠진다() {
        assertThat(extractor.extract("[속보] 정부, 반도체 지원책 2026년 발표 예정(종합)"))
                .containsExactlyInAnyOrder("정부", "반도체", "지원", "예정");
        assertThat(extractor.extract("단독 기자 오늘 관련 반도체 수출")).containsExactlyInAnyOrder("반도체", "수출");
    }

    @Test
    void 전각_문자와_반각_문자의_결과가_같다() {
        assertThat(extractor.extract("ＡＩ 반도체")).isEqualTo(extractor.extract("AI 반도체"));
    }

    @Test
    void 말줄임표와_따옴표와_가운뎃점이_있어도_명사가_나온다() {
        assertThat(extractor.extract("\"반도체 겨울 온다\"…'메모리' 가격·재고 우려"))
                .containsExactlyInAnyOrder("반도체", "겨울", "메모리", "가격", "재고", "우려");
    }

    @Test
    void 빈_제목이나_특수문자만_있는_제목은_빈_집합이다() {
        assertThat(extractor.extract("")).isEmpty();
        assertThat(extractor.extract("   ")).isEmpty();
        assertThat(extractor.extract("…!!·「」")).isEmpty();
    }

    @Test
    void 같은_사건의_두_제목은_명사가_겹친다() {
        assertThat(commonNouns("현대차증권 해킹에 고객 1만9225명 정보 유출", "현대차증권도 뚫렸다…고객 1만9225명 정보 유출"))
                .containsExactlyInAnyOrder("현대차", "증권", "고객", "정보", "유출");
    }

    @Test
    void 여러_스레드에서_동시에_불러도_결과가_같다() throws Exception {
        List<String> titles = List.of(
                "현대차증권 해킹에 고객 1만9225명 정보 유출",
                "삼성전자, 내년 HBM 출하량 점유율 '1위' 전망",
                "[2026 하반기 혁신상품 대상] 아이티원, 피지컬 AI 건설로봇",
                "\"반도체 겨울 온다\"…'메모리' 가격·재고 우려");
        Map<String, Set<String>> expected =
                titles.stream().collect(Collectors.toMap(Function.identity(), extractor::extract));
        int threadCount = 8;
        int repeat = 100;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < threadCount; i++) {
                Callable<Boolean> task = () -> {
                    start.await();
                    for (int r = 0; r < repeat; r++) {
                        for (String title : titles) {
                            if (!extractor.extract(title).equals(expected.get(title))) {
                                return false;
                            }
                        }
                    }
                    return true;
                };
                futures.add(executor.submit(task));
            }
            start.countDown();

            for (Future<Boolean> future : futures) {
                assertThat(future.get()).isTrue();
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private static Set<String> commonNouns(String first, String second) {
        Set<String> common = new HashSet<>(extractor.extract(first));
        common.retainAll(extractor.extract(second));
        return common;
    }
}
