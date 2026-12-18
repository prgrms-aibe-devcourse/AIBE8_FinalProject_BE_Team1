# #38 목록 공통 응답 CursorResponse 추가

- 이슈: #38 · 담당: 태민 · 작성일: 2026-12-04

## 한 줄 요약

무한 스크롤 목록 API가 같은 모양(`items`, `nextCursor`, `hasNext`)으로 응답하도록 `global/response/CursorResponse`를 만들었다.

## 한 일

| 종류      | 내용                                                                                                      |
|-----------|-----------------------------------------------------------------------------------------------------------|
| 새 클래스 | `global/response/CursorResponse<T>` — 목록, 다음 커서, 다음 페이지 여부를 담는 record                     |
| 테스트    | `CursorResponseTest` — 커서를 그대로 담는지, `hasNext`가 false면 커서가 null인지, `empty()`가 빈 응답인지 |

- 커서(cursor): 다음 페이지를 어디부터 읽을지 알려 주는 표시. 마지막으로 보낸 항목의 값으로 만든다.

## 흐름

```
GET /api/... ?cursor=(없음 → 첫 페이지)
 → Controller → Service
      ① cursor가 있으면 해석해서 그 다음 항목부터 조회
      ② 조회 결과가 없으면 CursorResponse.empty()
      ③ 마지막 항목으로 다음 커서 문자열을 만든다
      ④ CursorResponse.of(items, nextCursor, hasNext)
           hasNext가 false면 nextCursor는 null로 바뀐다
 → 200 { "items": [...], "nextCursor": "310", "hasNext": true }

프론트는 nextCursor를 해석하지 않고 다음 요청의 cursor에 그대로 돌려준다.
hasNext가 false면 더 요청하지 않는다.
```

- 성공 응답은 공통 래퍼로 감싸지 않는다. `CursorResponse`가 그대로 응답 본문이 된다 (`global/response/package-info.java`).

## 핵심 메서드

### `CursorResponse.of(items, nextCursor, hasNext)`

- 하는 일: 응답을 만든다. 다음 페이지가 없으면 넘겨받은 커서를 버리고 null을 넣는다.
- 왜: 마지막 페이지에 커서가 남아 있으면 프론트가 더 요청할 수 있다. 커서를 만드는 각 도메인 코드가 null 처리를 잊어도 응답이 항상 같은 규칙을 따르게 하려고 여기서 한 번에 막는다.

```java
public static <T> CursorResponse<T> of(List<T> items, String nextCursor, boolean hasNext) {
    return new CursorResponse<>(items, hasNext ? nextCursor : null, hasNext);
}
```

### `CursorResponse.empty()`

- 하는 일: 빈 목록, 커서 null, `hasNext` false인 응답을 만든다.
- 왜: 구독이 없을 때처럼 조회 없이 바로 빈 응답을 줄 때 쓴다. 도메인마다 같은 코드를 반복하지 않게 하고, items를 null이 아닌 빈 리스트로 줘서 프론트가 그대로 map할 수 있게 한다.

```java
return new CursorResponse<>(List.

of(), null,false);
```

### `nextCursor`가 `String`인 이유

- 뉴스 목록은 발행 시각 순이라 커서에 발행 시각과 id 두 값이 필요하다. 예: `2026-12-08T08:30:00|310`
- 다른 도메인은 id를 문자열로 넣으면 같은 클래스를 쓸 수 있다 (이슈 #38).

## 다른 사람이 쓰는 법

```java
// id만 쓰는 도메인
Long lastId = cursor == null ? null : Long.parseLong(cursor);       // 읽기
String nextCursor = String.valueOf(items.get(items.size() - 1).id()); // 넣기
return CursorResponse.

of(items, nextCursor, hasNext);
```

- 다음 페이지가 없을 때 커서를 직접 null로 만들 필요 없다. `of()`가 처리한다.
- API 명세서 공통 규칙의 `nextCursor: 123`은 문자열(`"123"`)이 된다.
- `global/response`는 팀장만 수정한다.

## 헷갈리기 쉬운 것

- **`static <T>` 메서드**: record의 `<T>`는 객체에 붙는 타입이라 static 메서드에서 쓸 수 없다. 그래서 메서드 앞에 `<T>`를 따로 선언한다. 호출할 때는
  `CursorResponse.of(newsList, ...)`처럼 넘긴 목록을 보고 타입이 정해진다.

## 한계·다음 이슈

- 커서를 만들고 읽는 코드는 각 도메인에 둔다. 뉴스 목록의 `발행시각|id` 형식은 뉴스 목록 이슈(NEWS-02, KEYWORD-05)에서 만든다.
- API 명세서의 `nextCursor` 타입 변경은 팀에 공유해야 한다.
