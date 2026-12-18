# #71 RSS·Atom 피드 읽기(RssReader) 추가

- 이슈: #71 · 담당: 현정 · 작성일: 2026-12-07

## 한 줄 요약

RSS 2.0과 Atom 피드 주소를 받아 같은 모양의 글 목록(FeedItem)으로 돌려주는 RssReader를 collect 패키지에 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `RssReader` · 피드를 받아 글 목록으로 바꿈 |
| 새 클래스 | `FeedItem` · 글 하나의 값 |
| 바뀐 것 | `build.gradle` · Rome 2.1.0 추가 |
| 바뀐 것 | `ErrorCode` · `FEED_READ_FAILED_EXCEPTION` 추가 |

FeedItem에 담는 값은 다섯 개다.

- `guid`: RSS의 guid나 Atom의 id다. 없으면 링크를 쓴다.
- `title`: 제목이다.
- `summary`: 피드에 적힌 HTML 그대로다. 정제는 다음 이슈에서 한다.
- `link`: 원문 링크다.
- `publishedAt`: 서울 시각이다. 발행 시각이 없으면 수정 시각을 쓰고 둘 다 없으면 null이다.

## 흐름

```
RssReader.read(url)
  ① HttpClient로 피드를 받는다 (연결 5초 · 전체 10초 · 10MB까지)
  ② 응답 상태가 200이 아니면 실패
  ③ Rome SyndFeedInput으로 해석한다 (RSS 2.0 · Atom 모두 SyndEntry)
  ④ SyndEntry마다 FeedItem으로 바꾼다
  실패하면 FEED_READ_FAILED_EXCEPTION (errors.reason에 원인)
```

## 핵심 메서드

### `RssReader.fetch()`

- 하는 일: 피드를 받되 시간과 크기를 제한한다.
- 왜: 외부 서버가 느리거나 아주 큰 응답을 보내도 수집 스레드가 묶이지 않게 한다.

```java
CompletableFuture<HttpResponse<byte[]>> future =
        httpClient.sendAsync(request, BodyHandlers.limiting(BodyHandlers.ofByteArray(), MAX_BYTES));
HttpResponse<byte[]> response = future.get(TOTAL_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
```

### `RssReader.summary()`

- 하는 일: 요약이 없으면 본문을 요약 자리에 쓴다.
- 왜: GeekNews Atom 피드는 summary 없이 content만 준다.

## 다른 사람이 쓰는 법

- `rssReader.read(source.getUrl())`를 부르면 글 목록이 나온다.
- 실패하면 `BusinessException`이 나오므로 수집하는 쪽에서 잡아 collect_log에 FAILED로 남긴다.
- summary는 HTML이 섞여 있으므로 그대로 저장하지 않는다.

## 헷갈리기 쉬운 것

**왜 Rome인가**
- 피드 파싱 방법으로 Rome · JDK 기본 XML 파서 · Jackson XML · jsoup을 비교했다.
- Rome은 피드마다 날짜 형식과 태그가 달라도 같은 모양으로 맞춰 준다.
- Jackson XML과 달리 RSS용과 Atom용 클래스를 따로 만들지 않아도 된다.

**DOCTYPE 거부**
- Rome 2.1.0은 DOCTYPE 선언을 기본으로 거부하고 외부 엔티티도 읽지 않는다.
- 그래서 피드에 외부 파일을 읽는 코드를 넣는 XXE 공격이 막힌다.
- 테스트 `DOCTYPE이_든_피드는_거부한다`로 확인한다.

**전체 시간 제한**
- `HttpRequest.timeout()`은 응답 헤더가 올 때까지만 잰다.
- 본문을 천천히 보내는 서버를 막으려고 `future.get()`에 시간 제한을 걸었다.

**크기 제한 10MB**
- 가장 큰 피드는 인프랩 약 3.8MB다. 글 50개의 본문 전체를 담는다.
- 토스는 약 720KB이고 뉴스와 GeekNews 피드는 100KB 아래다.
- 처음에 5MB로 잡았다가 인프랩과 여유가 작아서 10MB로 올렸다.
- 넘으면 그 출처만 수집 실패로 끝나고 다른 출처와 API는 영향을 받지 않는다.

**`BodyHandlers.limiting`**
- Java 25에 들어온 기능이다.
- 받은 본문이 정한 크기를 넘으면 받기를 멈추고 IOException을 낸다.

## 확인 결과

- `RssReaderTest` 7개가 통과했다. 테스트 안에서 JDK HttpServer를 띄워 인터넷에 접속하지 않는다.
- 실제 피드 11곳을 읽었고 모두 성공했다.
  - 기술 블로그 9곳은 날짜와 요약이 빠진 글이 없었다.
  - GeekNews는 처음에 요약 20개가 비어서 본문을 요약으로 쓰게 고쳤다.
  - 뉴스 RSS 2곳(이투데이 · TechCrunch)도 읽었다. 이투데이는 요약이 빈 글이 2개 있었다.

## 한계·다음 이슈

- 요약 정제(HTML 태그 제거 · 150자 자르기 · 빈 요약 버리기)는 다음 이슈에서 jsoup으로 한다.
  - 요약이 빈 글은 기술 블로그와 뉴스 모두 저장하지 않는다. 뉴스는 태민님과 정했다.
- 시간 제한 테스트는 10초가 걸려서 넣지 않았다.
- collect 패키지를 `api/`와 `rss/`로 나누는 일은 이 PR 머지 뒤에 따로 한다. 문서 규칙은 #74에서 먼저 반영했다.
- User-Agent 헤더는 보내지 않는다. 실제 피드가 모두 읽혀서 막히는 피드가 생기면 넣는다.
