# #126 RSS 수집이 끝나면 새로 저장한 글을 이벤트로 알리기

- 이슈: #126 · 담당: 현정 · 작성일: 2026-12-11

## 한 줄 요약

RSS 출처의 수집이 끝나면 CollectService가 collect_log를 저장한 뒤 새로 저장한 글 id를 담아 CollectCompletedEvent를 보낸다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 것 | `CollectCompletedEvent` · `sourceId` · `newArticleIds` |
| 바뀐 것 | `RssCollector` · 받은 목록에 저장한 글 id를 넣음 |
| 바뀐 것 | `CollectService` · collect_log 저장 뒤 이벤트를 보냄 |
| 테스트 | `CollectServiceTest` 6개 추가 |

## 흐름

```
CollectService.run()
  ① collect_log RUNNING 저장
  ② newArticleIds 빈 목록 만들기
  ③ RSS 출처면 RssCollector.collect(source, newArticleIds)
       글을 저장할 때마다 id를 newArticleIds에 넣음
       중간에 예외가 나도 넣은 id는 남음
  ④ SUCCESS나 FAILED로 collect_log 저장
  ⑤ API 출처가 아니면 publishEvent(new CollectCompletedEvent(sourceId, newArticleIds 복사본))
       리스너가 같은 스레드에서 바로 실행되고 끝나야 돌아옴
```

## 이벤트를 보내는 경우

| 경우 | 이벤트 | newArticleIds |
| --- | --- | --- |
| RSS 수집 성공 | 보냄 | 새로 저장한 글 id |
| 새 글 없음 | 보냄 | 빈 목록 |
| 피드 읽기 실패 | 보냄 | 빈 목록 |
| 글 저장 중 실패 | 보냄 | 실패 전까지 저장한 글 id |
| API 출처 | 안 보냄 | |
| 없는 출처 · 꺼진 출처 · LOCKED | 안 보냄 | |

## 핵심 메서드

### `CollectService.run()`

- 하는 일: 목록을 만들어 RssCollector에 넘기고 collect_log를 저장한 뒤 이벤트를 보낸다.
- 왜 목록을 넘기나: 예외가 나면 collect()가 결과를 돌려주지 못한다. 목록을 밖에서 만들어 넘기면 실패 전까지 저장한 id가 남는다.
- 왜 저장 뒤에 보내나: 리스너에서 예외가 새어 나와도 collect_log가 RUNNING으로 남지 않는다.

```java
CollectLog finished = collectLogRepository.save(collectLog);
if (source.getFormat() != SourceFormat.API)
    eventPublisher.publishEvent(new CollectCompletedEvent(sourceId, List.copyOf(newArticleIds)));
return finished;
```

## 다른 사람이 쓰는 법

- 이벤트는 모든 RSS 출처(뉴스 · 기술 블로그 · GeekNews)의 수집이 끝날 때마다 나간다.
- 리스너는 다른 도메인의 RSS 수집이 끝날 때도 실행된다. 리스너 첫 줄에서 sourceId가 자기 출처 id인지 확인한다.
- 이벤트는 트랜잭션 밖에서 보낸다.
- `@TransactionalEventListener`로 받으면 `fallbackExecution = true`를 꼭 넣는다.
  - 넣지 않으면 Spring이 "No transaction is active - skipping" 로그만 남기고 리스너를 실행하지 않는다.

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
public void handle(CollectCompletedEvent event) { ... }
```

- 이벤트를 받을 때 글은 `save()`마다 이미 커밋되어 있어서 바로 읽을 수 있다.
- 리스너 안의 예외는 리스너가 잡는다. 잡지 않으면 수집 스레드로 올라온다.
- `newArticleIds`는 바꿀 수 없는 목록이다.

## 헷갈리기 쉬운 것

**트랜잭션 밖에서 보낸다는 뜻**
- `collect()`에는 `@Transactional`이 없다.
- `save()`마다 트랜잭션이 따로 열리고 커밋된다.
- 그래서 이벤트를 보낼 때 열린 트랜잭션이 없다.

**새 글이 없어도 보내는 이유**
- 이벤트 이름이 "수집이 끝났다"는 뜻이라서 수집이 끝날 때마다 보낸다.

## 확인 결과

- `./gradlew spotlessCheck test`가 통과했다. (테스트 302개)
- `CollectServiceTest`
  - 성공하면 새로 저장한 글 id를 담아 한 번 보낸다.
  - 새 글이 없거나 피드를 읽지 못하면 빈 목록으로 보낸다.
  - 글 저장 중 실패하면 그 전에 저장한 글 id로 보낸다.
  - 이벤트를 받을 때 collect_log는 이미 SUCCESS로 저장되어 있다.
  - API 출처는 보내지 않는다.

## 한계·다음 이슈

- API 출처는 이벤트를 보내지 않는다. API 담당 코드가 저장한 id를 직접 안다.
- 각 도메인이 자기 출처 id를 아는 방법은 다음 이슈인 출처 등록 API에서 정한다.
- 리스너는 수집 스레드에서 실행되어 뉴스 처리 시간만큼 그 수집 스레드가 다음 수집을 늦게 받는다.
