package com.readme.domain.collect.rss;

import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;

/**
 * RSS 2.0·Atom 피드 주소를 받아 글 목록으로 바꾼다.
 * 해석은 Rome이 하고 DOCTYPE이 든 피드는 Rome이 거부한다.
 * 연결 5초·전체 10초를 넘거나 응답이 10MB를 넘으면 실패로 본다.
 */
@Component
public class RssReader {

    static final long MAX_BYTES = 10 * 1024 * 1024;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration TOTAL_TIMEOUT = Duration.ofSeconds(10);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public List<FeedItem> read(String url) {
        try {
            return parse(fetch(url));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw readFailed(e);
        } catch (IOException | FeedException | ExecutionException | TimeoutException | IllegalArgumentException e) {
            throw readFailed(e);
        }
    }

    private byte[] fetch(String url) throws InterruptedException, ExecutionException, TimeoutException, IOException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        CompletableFuture<HttpResponse<byte[]>> future =
                httpClient.sendAsync(request, BodyHandlers.limiting(BodyHandlers.ofByteArray(), MAX_BYTES));
        try {
            HttpResponse<byte[]> response = future.get(TOTAL_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            if (response.statusCode() != 200) {
                throw new IOException("응답 상태 " + response.statusCode());
            }
            return response.body();
        } finally {
            future.cancel(true);
        }
    }

    private List<FeedItem> parse(byte[] body) throws IOException, FeedException {
        try (XmlReader reader = new XmlReader(new ByteArrayInputStream(body))) {
            return new SyndFeedInput()
                    .build(reader).getEntries().stream().map(this::toItem).toList();
        }
    }

    private FeedItem toItem(SyndEntry entry) {
        String guid = entry.getUri() != null ? entry.getUri() : entry.getLink();
        String title = entry.getTitle() != null ? entry.getTitle().strip() : null;
        String summary = summary(entry);
        Date date = entry.getPublishedDate() != null ? entry.getPublishedDate() : entry.getUpdatedDate();
        LocalDateTime publishedAt = date != null ? LocalDateTime.ofInstant(date.toInstant(), SEOUL) : null;
        return new FeedItem(guid, title, summary, entry.getLink(), publishedAt);
    }

    private String summary(SyndEntry entry) {
        if (entry.getDescription() != null) {
            return entry.getDescription().getValue();
        }
        return entry.getContents().isEmpty()
                ? null
                : entry.getContents().getFirst().getValue();
    }

    private BusinessException readFailed(Exception e) {
        return new BusinessException(ErrorCode.FEED_READ_FAILED_EXCEPTION, Map.of("reason", String.valueOf(e)));
    }
}
