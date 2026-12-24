package grep.teum.domain.news.service.event;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.news.entity.NewsArticle;
import grep.teum.domain.news.entity.NewsEvent;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.repository.NewsArticleRepository;
import grep.teum.domain.news.repository.NewsEventRepository;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class NewsEventServiceTest {

    private static final LocalDateTime PUBLISHED_AT = LocalDateTime.of(2026, 12, 22, 9, 0);
    private static final String SADD_LONG = "'사드기밀 유출' 정의용-정경두 1심 선고유예…서주석 집행유예 2년";
    private static final String SADD_SHORT = "사드기밀 유출 정의용 정경두 1심 선고유예";
    private static final String US_CHIP_EXPORT = "미국 반도체 수출 규제 강화";
    private static final long SOURCE_ID = 990_312L;
    private static final String UNGRADED = "reuters.com";
    private static final String GRADE_1 = "it.chosun.com";
    private static final String GRADE_2 = "news1.kr";
    private static final String NO_SUMMARY = "";
    private static final String SUMMARY = "요약";

    @Autowired
    private NewsEventService newsEventService;

    @Autowired
    private NewsEventRepository newsEventRepository;

    @Autowired
    private NewsArticleRepository newsArticleRepository;

    @Autowired
    private TitleNounExtractor titleNounExtractor;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 같은_사건의_두_기사는_한_사건으로_묶이고_먼저_들어온_기사만_대표다() {
        NewsArticle first = assign(SADD_LONG);
        NewsArticle second = assign(SADD_SHORT);

        assertThat(first.getEvent()).isNotNull();
        assertThat(second.getEvent()).isSameAs(first.getEvent());
        assertThat(first.isRepresentative()).isTrue();
        assertThat(second.isRepresentative()).isFalse();
    }

    @Test
    void 공통_명사_비율이_40퍼센트보다_낮은_다른_사건은_묶이지_않는다() {
        NewsArticle chungAng = assign("중앙대 기말고사 AI 부정행위 적발…의심 학생 대상 검증시험(종합)");
        NewsArticle korea = assign("고려대 기말고사서 대규모 AI 부정행위 의혹…120명 사용 인정");

        assertThat(korea.getEvent()).isNotNull().isNotSameAs(chungAng.getEvent());
        assertThat(chungAng.isRepresentative()).isTrue();
        assertThat(korea.isRepresentative()).isTrue();
    }

    @Test
    void 흔한_명사를_빼면_핵심_명사가_2개_미만인_제목은_사건_없이_대표로_남는다() {
        long eventsBefore = newsEventRepository.count();

        NewsArticle dalpa = assign("달파, 470억원 규모 시리즈A 투자 유치");
        NewsArticle pickle = assign("피클, 시리즈B 투자 유치");

        assertThat(dalpa.getEvent()).isNull();
        assertThat(pickle.getEvent()).isNull();
        assertThat(dalpa.isRepresentative()).isTrue();
        assertThat(pickle.isRepresentative()).isTrue();
        assertThat(newsEventRepository.count()).isEqualTo(eventsBefore);
    }

    @Test
    void ai와_기술과_사업만_겹치는_다른_사건은_묶이지_않는다() {
        NewsArticle kisa = assign("KISA, AI 보안관제 기술로 130억원 사업화 성과");
        NewsArticle timeX = assign("타임X AI, 혈액 진단 기술에 AI 접목…치매 예방 플랫폼 사업 검토");

        assertThat(timeX.getEvent()).isNotNull().isNotSameAs(kisa.getEvent());
        assertThat(kisa.isRepresentative()).isTrue();
        assertThat(timeX.isRepresentative()).isTrue();
    }

    @Test
    void ai와_명사_하나만_겹치는_두_기사는_묶이지_않는다() {
        NewsArticle innovation = assign("[2026년 하반기 혁신상품 대상]“AI 에이전트·제로트러스트·피지컬AI”…현장에서 증명하는 실행의 시대");
        NewsArticle chatbot = assign("1세대 챗봇 '심심이', AI 에이전트로 부활한다");

        assertThat(chatbot.getEvent()).isNotNull().isNotSameAs(innovation.getEvent());
        assertThat(innovation.isRepresentative()).isTrue();
        assertThat(chatbot.isRepresentative()).isTrue();
    }

    @Test
    void 흔한_명사를_빼도_복합비행_성공_두_기사는_묶인다() {
        NewsArticle first = assign("KAI, FA-50·무인기 복합비행 성공…AI 자율비행도 검증");
        NewsArticle second = assign("KAI, FA-50·무인기 복합비행 성공…AI 조종사 자율비행도");

        assertThat(first.getEvent()).isNotNull();
        assertThat(second.getEvent()).isSameAs(first.getEvent());
        assertThat(second.isRepresentative()).isFalse();
    }

    @Test
    void 흔한_명사를_빼도_현대차증권_해킹_두_기사는_묶인다() {
        NewsArticle first = assign("현대차증권 해킹에 고객 1만9225명 정보 유출");
        NewsArticle second = assign("현대차증권도 뚫렸다…고객 1만9225명 정보 유출");

        assertThat(first.getEvent()).isNotNull();
        assertThat(second.getEvent()).isSameAs(first.getEvent());
        assertThat(second.isRepresentative()).isFalse();
    }

    @Test
    void 공통_명사_2개이고_작은_쪽의_정확히_40퍼센트면_묶인다() {
        NewsArticle us = assign(US_CHIP_EXPORT);
        NewsArticle china = assign("중국 반도체 수출 관세 인상");

        assertThat(china.getEvent()).isSameAs(us.getEvent());
        assertThat(china.isRepresentative()).isFalse();
    }

    @Test
    void 공통_명사가_1개면_비율이_높아도_묶이지_않는다() {
        NewsArticle price = assign("반도체 가격");
        NewsArticle yield = assign("반도체 수율");

        assertThat(yield.getEvent()).isNotNull().isNotSameAs(price.getEvent());
        assertThat(yield.isRepresentative()).isTrue();
    }

    @Test
    void 여러_사건이_기준을_넘으면_비율이_높은_사건에_묶인다() {
        NewsEvent lowerRatio = saveEvent("관세 반도체 수출 인상 중국");
        NewsEvent higherRatio = saveEvent("규제 미국 반도체 일본 한국");

        NewsArticle article = assign(US_CHIP_EXPORT);

        assertThat(lowerRatio.getId()).isLessThan(higherRatio.getId());
        assertThat(article.getEvent()).isSameAs(higherRatio);
    }

    @Test
    void 비율이_같으면_공통_명사가_많은_사건에_묶인다() {
        NewsEvent fewerCommon = saveEvent("규제 미국");
        NewsEvent moreCommon = saveEvent("규제 미국 반도체 수출");

        NewsArticle article = assign(US_CHIP_EXPORT);

        assertThat(fewerCommon.getId()).isLessThan(moreCommon.getId());
        assertThat(article.getEvent()).isSameAs(moreCommon);
    }

    @Test
    void 비율과_공통_명사_수가_같으면_먼저_생긴_사건에_묶인다() {
        NewsEvent earlier = saveEvent("규제 미국 반도체");
        saveEvent("규제 미국 반도체");

        NewsArticle article = assign(US_CHIP_EXPORT);

        assertThat(article.getEvent()).isSameAs(earlier);
    }

    @Test
    void 생긴_지_25시간_지난_사건과는_묶이지_않는다() {
        long oldEventId = insertEvent("규제 미국 반도체", LocalDateTime.now().minusHours(25));

        NewsArticle article = assign(US_CHIP_EXPORT);

        assertThat(article.getEvent()).isNotNull();
        assertThat(article.getEvent().getId()).isNotEqualTo(oldEventId);
        assertThat(article.isRepresentative()).isTrue();
    }

    @Test
    void 생긴_지_23시간_된_사건과는_묶인다() {
        long recentEventId = insertEvent("규제 미국 반도체", LocalDateTime.now().minusHours(23));
        insertRepresentative(recentEventId);

        NewsArticle article = assign(US_CHIP_EXPORT);

        assertThat(article.getEvent().getId()).isEqualTo(recentEventId);
        assertThat(article.isRepresentative()).isFalse();
    }

    @Test
    void 실시간_블록_기사는_사건이_생기지_않는다() {
        long eventsBefore = newsEventRepository.count();

        NewsArticle article = assign(SADD_LONG, Block.REALTIME);

        assertThat(article.getEvent()).isNull();
        assertThat(article.isRepresentative()).isTrue();
        assertThat(newsEventRepository.count()).isEqualTo(eventsBefore);
    }

    @Test
    void 대표_명사는_흔한_명사를_빼기_전_명사를_정렬해_공백으로_잇는다() {
        NewsArticle article = assign("삼성전자 반도체 투자 확대");

        assertThat(article.getEvent().getRepNouns()).isEqualTo("반도체 삼성전자 투자 확대");
    }

    @Test
    void 대표_명사는_500자까지_앞에서부터_넣고_넘치는_명사는_뺀다() {
        List<String> nouns = new ArrayList<>();
        for (int i = 0; i < 99; i++) {
            nouns.add("b" + letters(i));
        }
        nouns.add("caaaa");
        String exactly500 = String.join(" ", nouns);
        nouns.add("zzzz");

        NewsArticle article = assign(String.join(" ", nouns));

        assertThat(exactly500).hasSize(500);
        assertThat(article.getEvent().getRepNouns()).isEqualTo(exactly500);
    }

    @Test
    void 첫_명사_하나가_정확히_500자여도_대표_명사에_들어간다() {
        String noun = "a".repeat(500);

        NewsArticle article = assign(noun + " 반도체");

        assertThat(article.getEvent().getRepNouns()).isEqualTo(noun);
    }

    @Test
    void 묶일_때_등급이_높은_새_기사가_대표가_되고_옛_대표는_대표가_아니며_대표_명사가_새_기사_명사로_바뀐다() {
        NewsArticle current = register(SADD_LONG, SUMMARY, UNGRADED, PUBLISHED_AT);
        String previousRepNouns = current.getEvent().getRepNouns();

        NewsArticle challenger = register(SADD_SHORT, NO_SUMMARY, GRADE_1, PUBLISHED_AT.plusHours(1));

        assertThat(challenger.getEvent()).isSameAs(current.getEvent());
        assertThat(challenger.isRepresentative()).isTrue();
        assertThat(current.isRepresentative()).isFalse();
        assertThat(challenger.getEvent().getRepNouns())
                .isEqualTo(repNounsOf(SADD_SHORT))
                .isNotEqualTo(previousRepNouns);
    }

    @Test
    void 묶일_때_등급이_같으면_요약_있는_새_기사가_대표가_된다() {
        NewsArticle current = register(SADD_LONG, NO_SUMMARY, GRADE_2, PUBLISHED_AT);

        NewsArticle challenger = register(SADD_SHORT, SUMMARY, GRADE_2, PUBLISHED_AT.plusHours(1));

        assertRepresentativeChanged(current, challenger);
    }

    @Test
    void 묶일_때_등급과_요약이_같으면_먼저_발행된_새_기사가_대표가_된다() {
        NewsArticle current = register(SADD_LONG, SUMMARY, GRADE_2, PUBLISHED_AT);

        NewsArticle challenger = register(SADD_SHORT, SUMMARY, GRADE_2, PUBLISHED_AT.minusMinutes(1));

        assertRepresentativeChanged(current, challenger);
    }

    @Test
    void 묶일_때_등급과_요약과_발행_시각이_같으면_articleId가_작은_새_기사가_대표가_된다() {
        long smallerId = insertArticle(SUMMARY, PUBLISHED_AT);
        long largerId = insertArticle(SUMMARY, PUBLISHED_AT);
        NewsArticle current = register(largerId, SADD_LONG, SUMMARY, GRADE_2, Block.NEWS, PUBLISHED_AT);

        NewsArticle challenger = register(smallerId, SADD_SHORT, SUMMARY, GRADE_2, Block.NEWS, PUBLISHED_AT);

        assertThat(smallerId).isLessThan(largerId);
        assertRepresentativeChanged(current, challenger);
    }

    @Test
    void 묶일_때_등급과_요약과_발행_시각이_같고_articleId가_큰_새_기사면_대표와_대표_명사가_그대로다() {
        NewsArticle current = register(SADD_LONG, SUMMARY, GRADE_2, PUBLISHED_AT);
        String previousRepNouns = current.getEvent().getRepNouns();

        NewsArticle challenger = register(SADD_SHORT, SUMMARY, GRADE_2, PUBLISHED_AT);

        assertRepresentativeKept(current, challenger, previousRepNouns);
    }

    @Test
    void 묶일_때_등급이_낮은_새_기사는_요약이_있고_먼저_발행돼도_대표가_되지_않고_대표_명사가_그대로다() {
        NewsArticle current = register(SADD_LONG, NO_SUMMARY, GRADE_1, PUBLISHED_AT);
        String previousRepNouns = current.getEvent().getRepNouns();

        NewsArticle challenger = register(SADD_SHORT, SUMMARY, UNGRADED, PUBLISHED_AT.minusHours(1));

        assertRepresentativeKept(current, challenger, previousRepNouns);
    }

    @Test
    void 묶일_때_요약이_없는_새_기사는_먼저_발행돼도_요약_있는_대표를_바꾸지_않는다() {
        NewsArticle current = register(SADD_LONG, SUMMARY, GRADE_2, PUBLISHED_AT);
        String previousRepNouns = current.getEvent().getRepNouns();

        NewsArticle challenger = register(SADD_SHORT, NO_SUMMARY, GRADE_2, PUBLISHED_AT.minusHours(1));

        assertRepresentativeKept(current, challenger, previousRepNouns);
    }

    private void assertRepresentativeChanged(NewsArticle current, NewsArticle challenger) {
        assertThat(challenger.getEvent()).isSameAs(current.getEvent());
        assertThat(challenger.isRepresentative()).isTrue();
        assertThat(current.isRepresentative()).isFalse();
        assertThat(challenger.getEvent().getRepNouns()).isEqualTo(repNounsOf(SADD_SHORT));
    }

    private void assertRepresentativeKept(NewsArticle current, NewsArticle challenger, String previousRepNouns) {
        assertThat(challenger.getEvent()).isSameAs(current.getEvent());
        assertThat(current.isRepresentative()).isTrue();
        assertThat(challenger.isRepresentative()).isFalse();
        assertThat(current.getEvent().getRepNouns()).isEqualTo(previousRepNouns);
    }

    private String repNounsOf(String title) {
        return String.join(" ", new TreeSet<>(titleNounExtractor.extract(title)));
    }

    private NewsArticle assign(String title) {
        return assign(title, Block.NEWS);
    }

    private NewsArticle assign(String title, Block block) {
        return register(insertArticle(NO_SUMMARY, PUBLISHED_AT), title, NO_SUMMARY, UNGRADED, block, PUBLISHED_AT);
    }

    private NewsArticle register(String title, String summary, String domain, LocalDateTime publishedAt) {
        return register(insertArticle(summary, publishedAt), title, summary, domain, Block.NEWS, publishedAt);
    }

    private NewsArticle register(
            long articleId, String title, String summary, String domain, Block block, LocalDateTime publishedAt) {
        NewsArticle article = new NewsArticle(articleId, "테스트 언론사", domain, block, publishedAt);
        newsEventService.assign(article, title, summary);
        return newsArticleRepository.save(article);
    }

    private long insertArticle(String summary, LocalDateTime publishedAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO article (source_id, guid, title, summary, link, published_at, created_at, updated_at)
                            VALUES (?, ?, '제목', ?, 'https://example.com', ?, NOW(6), NOW(6))
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setLong(1, SOURCE_ID);
                    statement.setString(2, UUID.randomUUID().toString());
                    statement.setString(3, summary);
                    statement.setObject(4, publishedAt);
                    return statement;
                },
                keyHolder);
        return keyHolder.getKey().longValue();
    }

    private NewsEvent saveEvent(String repNouns) {
        return newsEventRepository.save(new NewsEvent(Block.NEWS, repNouns));
    }

    private long insertEvent(String repNouns, LocalDateTime createdAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(
                connection -> {
                    PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO news_event (block, rep_nouns, created_at, updated_at)
                            VALUES ('NEWS', ?, ?, ?)
                            """, Statement.RETURN_GENERATED_KEYS);
                    statement.setString(1, repNouns);
                    statement.setObject(2, createdAt);
                    statement.setObject(3, createdAt);
                    return statement;
                },
                keyHolder);
        return keyHolder.getKey().longValue();
    }

    private void insertRepresentative(long eventId) {
        jdbcTemplate.update("""
                INSERT INTO news_article
                    (article_id, event_id, publisher_name, publisher_domain, block, is_representative, published_at,
                     created_at, updated_at)
                VALUES (?, ?, '테스트 언론사', ?, 'NEWS', true, ?, NOW(6), NOW(6))
                """, insertArticle(SUMMARY, PUBLISHED_AT), eventId, GRADE_1, PUBLISHED_AT);
    }

    private static String letters(int number) {
        char first = (char) ('a' + number / (26 * 26));
        char second = (char) ('a' + number / 26 % 26);
        char third = (char) ('a' + number % 26);
        return "" + first + second + third;
    }
}
