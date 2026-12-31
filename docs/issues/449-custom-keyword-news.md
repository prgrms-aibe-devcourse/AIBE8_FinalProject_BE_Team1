# #449 직접 쓴 단어로 뉴스 키워드 구독

- 이슈: #449 · 담당: 태민 · 작성일: 2026-12-31

## 한 줄 요약

키워드 파일에 없는 단어도 직접 써서 구독할 수 있고, 최근 3일 기사와 앞으로 들어올 기사에 그 단어의 태그가 붙는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/subscriptions` — 없는 단어는 새로 등록해 구독한다. 등록할 수 없는 단어는 400 |
| API | `GET /api/subscriptions` — 회원이 쓴 단어는 `userAdded`가 `true`, `category`가 `null` |
| DB | `keyword.origin` 추가 (`SYSTEM`, `USER`). `category`는 `USER`만 비울 수 있다 |
| 새 메서드 | `KeywordService.findOrRegister()` — 단어를 찾고, 없으면 등록한다 |
| 새 클래스 | `KeywordRegisteredEvent` — 단어를 새로 등록했을 때만 발행하는 이벤트 |
| 새 클래스 | `KeywordMatcherListener` — 등록이 커밋되면 비교 목록을 다시 불러온다 |
| 새 클래스 | `NewsKeywordListener` — 최근 3일 뉴스 기사에 태그를 붙인다 |
| 바뀐 것 | `KeywordMatcher.match()` — 카테고리와 이투데이 거르기는 `SYSTEM` 키워드로만 정한다 |

## 흐름

```
POST /api/subscriptions
 → SubscriptionService.subscribe()            한 트랜잭션
     ① 회원의 구독 개수 행을 잠근다
     ② KeywordService.findOrRegister()
          단어나 별칭으로 찾는다 → 있으면 그 키워드를 쓴다
          없으면 검사한다        → 공백을 뺀 길이가 2~20자가 아니면 400
                                 → 글자가 하나도 없으면 400
          on duplicate key로 넣고 잠금 읽기로 다시 찾는다
          내가 넣었으면 KeywordRegisteredEvent 발행
            → NewsKeywordListener: 최근 3일 기사에 태그를 붙인다
     ③ 구독이 10개면 409 → 단어와 태그도 함께 취소된다
     ④ 구독을 저장한다
 → 커밋
     → KeywordMatcherListener: 비교 목록을 다시 불러온다
 → 이후 수집되는 기사는 match()가 새 단어도 찾는다
```

## 핵심 메서드

### `KeywordService.register()`

- 하는 일: 새 단어를 검사하고 등록한다
- 왜: 두 회원이 같은 단어를 동시에 등록하면 늦은 쪽은 상대가 커밋할 때까지 기다린다. 일반 SELECT는 트랜잭션이 처음 읽은 시점의 데이터를 보여 줘서 상대가 넣은 행을 못 볼 수 있다. 잠금 읽기는 항상 최신 행을 읽는다

```java
boolean created =
        keywordRepository.createUserKeywordIfAbsent(displayWord, normalizedWord, LocalDateTime.now(SEOUL)) == 1;
Keyword keyword =
        keywordRepository.findByNormalizedWordForUpdate(normalizedWord).orElseThrow();
```

### `KeywordMatcher.match()`

- 하는 일: `keywordIds`에는 `USER` 단어도 넣고, `categories`와 `hasCollectKeyword`는 `SYSTEM` 키워드만 본다
- 왜: 회원이 쓴 단어 때문에 기사 카테고리나 저장 여부가 바뀌면 다른 회원의 화면까지 달라진다

### `NewsArticleService.tagSavedArticles()`

- 하는 일: 저장된 기사 중 단어가 들어 있는 기사에 태그를 붙인다
- 왜: 새 기사를 비교할 때와 같은 `KeywordMatcher`를 써서 띄어쓰기와 영어 단어 경계 규칙이 같다

## 다른 사람이 쓰는 법

- 단어로 키워드를 찾거나 등록할 때는 `KeywordService.findOrRegister(word)`를 쓴다. 호출하는 쪽 트랜잭션에 참여하므로 그 뒤에 예외가 나면 등록도 취소된다.
- 저장된 글에 태그를 붙이려면 `KeywordRegisteredEvent`를 `@EventListener`로 받고, `KeywordService.getMatcherOf(keywordId)`로 비교한다.
- `keyword.category`는 `USER` 키워드에서 `null`이다.

## 헷갈리기 쉬운 것

- `@EventListener`는 이벤트를 발행한 트랜잭션 안에서 바로 실행된다. `@TransactionalEventListener`는 커밋된 뒤에 실행된다.
- `volatile`은 한 스레드가 바꾼 값을 다른 스레드가 바로 보게 한다.
- `on duplicate key update`의 결과는 새로 넣으면 1, 이미 있던 행을 고치면 2이다.

## 한계·다음 이슈

- 나중에 기본 키워드나 별칭을 추가할 때 `USER` 단어와 겹치는지 확인해야 한다. 시작할 때의 중복 검사는 `SYSTEM`만 본다.
- 비교 목록은 서버 메모리에 있다. 서버를 여러 대로 늘리면 다른 서버는 재시작하기 전까지 새 단어를 모른다.
- 태그를 붙이는 순간과 비교 목록을 다시 불러오는 순간 사이에 저장된 기사에는 새 단어의 태그가 붙지 않을 수 있다.
- 구독자가 0명이 돼도 단어와 태그를 지우지 않는다.
- 테크 피드 구독은 다음 이슈에서 연결한다.
