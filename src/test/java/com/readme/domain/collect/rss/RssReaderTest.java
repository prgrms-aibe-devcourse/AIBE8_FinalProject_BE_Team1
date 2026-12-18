package com.readme.domain.collect.rss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RssReaderTest {

    private static final String RSS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>블로그</title><link>https://blog.example.com</link>
              <item>
                <title>첫 글</title>
                <link>https://blog.example.com/1</link>
                <guid>post-1</guid>
                <description><![CDATA[<p>요약 & 내용</p>]]></description>
                <pubDate>Mon, 07 Dec 2026 00:00:00 GMT</pubDate>
              </item>
              <item>
                <title>guid 없는 글</title>
                <link>https://blog.example.com/2</link>
              </item>
            </channel></rss>
            """;

    private static final String ATOM = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom"><title>피드</title><id>feed</id>
              <updated>2026-12-07T09:00:00+09:00</updated>
              <entry>
                <title>아톰 글</title>
                <link href="https://feed.example.com/1"/>
                <id>tag:feed.example.com,2026:1</id>
                <summary>아톰 요약</summary>
                <updated>2026-12-07T09:00:00+09:00</updated>
              </entry>
              <entry>
                <title>본문만 있는 글</title>
                <link href="https://feed.example.com/2"/>
                <id>tag:feed.example.com,2026:2</id>
                <content type="html">아톰 본문</content>
                <updated>2026-12-07T09:00:00+09:00</updated>
              </entry>
            </feed>
            """;

    private static final String TITLE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>뉴스</title><link>https://news.example.com</link>
              <item>
                <title><![CDATA[ 가운데  공백 제목 ]]></title>
                <link>https://news.example.com/1</link>
              </item>
            </channel></rss>
            """;

    // 외부 엔티티로 서버 파일을 읽으려는 피드
    private static final String DOCTYPE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE rss [<!ENTITY xxe SYSTEM "file:///etc/hosts">]>
            <rss version="2.0"><channel><title>&xxe;</title><link>https://evil.example.com</link></channel></rss>
            """;

    private final RssReader rssReader = new RssReader();
    private HttpServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void RSS_2_0_글을_읽는다() {
        List<FeedItem> items = rssReader.read(serve("/rss", RSS.getBytes(StandardCharsets.UTF_8)));

        assertThat(items).hasSize(2);
        assertThat(items.getFirst())
                .isEqualTo(new FeedItem(
                        "post-1",
                        "첫 글",
                        "<p>요약 & 내용</p>",
                        "https://blog.example.com/1",
                        LocalDateTime.of(2026, 12, 7, 9, 0)));
    }

    @Test
    void guid가_없으면_링크를_guid로_쓰고_발행_시각은_null이다() {
        FeedItem item = rssReader
                .read(serve("/rss", RSS.getBytes(StandardCharsets.UTF_8)))
                .get(1);

        assertThat(item.guid()).isEqualTo("https://blog.example.com/2");
        assertThat(item.publishedAt()).isNull();
    }

    @Test
    void Atom_글을_같은_모양으로_읽는다() {
        List<FeedItem> items = rssReader.read(serve("/atom", ATOM.getBytes(StandardCharsets.UTF_8)));

        assertThat(items.getFirst())
                .isEqualTo(new FeedItem(
                        "tag:feed.example.com,2026:1",
                        "아톰 글",
                        "아톰 요약",
                        "https://feed.example.com/1",
                        LocalDateTime.of(2026, 12, 7, 9, 0)));
    }

    @Test
    void Atom에_요약이_없으면_본문을_요약으로_쓴다() {
        List<FeedItem> items = rssReader.read(serve("/atom", ATOM.getBytes(StandardCharsets.UTF_8)));

        assertThat(items.get(1).summary()).isEqualTo("아톰 본문");
    }

    @Test
    void 제목_앞뒤_공백을_지우고_가운데_공백은_둔다() {
        // given
        String url = serve("/title", TITLE.getBytes(StandardCharsets.UTF_8));

        // when
        FeedItem item = rssReader.read(url).getFirst();

        // then
        assertThat(item.title()).isEqualTo("가운데  공백 제목");
    }

    @Test
    void DOCTYPE이_든_피드는_거부한다() {
        assertReadFailed(serve("/doctype", DOCTYPE.getBytes(StandardCharsets.UTF_8)), "DOCTYPE");
    }

    @Test
    void 응답이_10MB를_넘으면_실패한다() {
        assertReadFailed(serve("/large", new byte[(int) RssReader.MAX_BYTES + 1]), "exceeds capacity");
    }

    @Test
    void 응답_상태가_200이_아니면_실패한다() {
        assertReadFailed("http://127.0.0.1:" + server.getAddress().getPort() + "/missing", "응답 상태 404");
    }

    // 실패 원인이 기대한 것인지 errors의 reason으로 함께 확인한다
    private void assertReadFailed(String url, String reason) {
        assertThatThrownBy(() -> rssReader.read(url)).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FEED_READ_FAILED_EXCEPTION);
            assertThat(e.getErrors().get("reason")).contains(reason);
        });
    }

    private String serve(String path, byte[] body) {
        server.createContext(path, exchange -> {
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }
}
