# #183 카테고리 파일 목록 API (탐색기에 보일 카테고리 이름과 파일 이름)

- 이슈: #183 · 담당: 태민 · 작성일: 2026-12-16

## 한 줄 요약

탐색기에 보일 카테고리 파일 목록(종류, 화면 이름, 확장자 없는 파일 이름)을 DB 조회 없이 `Category` enum에서 만들어 주는 `GET /api/public/news/categories`를 추가했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/news/categories`: 카테고리 파일 목록을 `Category` 선언 순서로 준다 (NEWS-01, 비로그인) |
| 새 클래스 | `NewsCategoryResponse(category, name, fileName)`: 응답 한 항목 |
| 바뀐 것 | `Category`: 화면 이름 `displayName` 필드와 `fileName()` 계산 메서드 추가 |
| 바뀐 것 | `NewsMapper`: `toCategoryResponse`(default 메서드), `toCategoryResponseList` 추가 |
| 바뀐 것 | `NewsListService.getCategories()`, `NewsController.getCategories()`, `NewsControllerDocs` |

응답 예시

```json
[
  { "category": "AI", "name": "AI", "fileName": "ai" },
  { "category": "DEV", "name": "개발/기술", "fileName": "dev" },
  ...
  { "category": "ETC", "name": "기타", "fileName": "etc" }
]
```

## 흐름

```
GET /api/public/news/categories (로그인 없이)
  → NewsController.getCategories()
  → NewsListService.getCategories()
       ① List.of(Category.values()): 선언 순서 AI, DEV, SECURITY, BIGTECH, STARTUP, ETC
       ② NewsMapper.toCategoryResponseList(): 항목마다 toCategoryResponse()
  → 200 [ {category, name, fileName} x 6 ]
```

DB를 읽지 않아서 실패하는 경우가 없다.

## 핵심 메서드

### `Category.fileName()`

- 하는 일: enum 이름을 소문자로 바꿔 확장자 없는 파일 이름을 만든다. `BIGTECH` → `bigtech`
- 왜 저장하지 않고 계산하나: 파일 이름이 모두 "enum 이름 소문자" 규칙에 맞는다. 화면 이름처럼 규칙이 없는 값만 `displayName` 필드로 둔다.
- 왜 확장자를 넣지 않나: 프론트는 폴더 구조 테마(THEME-02)마다 `toNewsFileName`으로 확장자와 대소문자를 정한다 (React `ai.tsx`, Spring `Ai.java`, Django `ai.py`). 서버가 `ai.tsx`를 보내면 Spring 테마에서 응답과 화면이 달라진다. 프론트는 받은 fileName에서 `toBaseName`으로 확장자를 떼어 쓰므로 고칠 것이 없다.
- 왜 `Locale.ROOT`인가: 서버 언어 설정에 따라 결과가 바뀌지 않게 하려고. 터키어 설정에서는 `"AI".toLowerCase()`의 `I`가 점 없는 `ı`로 바뀐다.

```java
public String fileName() {
    return name().toLowerCase(Locale.ROOT);
}
```

### `NewsMapper.toCategoryResponse()`

- 하는 일: `Category` 하나를 `NewsCategoryResponse`로 바꾼다. 목록 변환(`toCategoryResponseList`)은 MapStruct가 이 메서드를 하나씩 불러 만든다.
- 왜 default 메서드인가: 입력이 enum이고, `fileName()`은 getter 모양(`getXxx`)이 아니라 자동 매핑이 안 된다. `@Mapping(expression = "...")`은 문자열이라 메서드 이름이 틀려도 컴파일러가 바로 확인하지 못한다.

```java
default NewsCategoryResponse toCategoryResponse(Category category) {
    return new NewsCategoryResponse(category, category.getDisplayName(), category.fileName());
}
```

## 다른 사람이 쓰는 법

- 카테고리 화면 이름이 필요하면 `Category.getDisplayName()`을 쓴다. 값은 AI, 개발/기술, 보안, 빅테크/산업, 스타트업/투자, 기타 (프론트 `sampleNews.ts`와 같음)
- 응답의 `fileName`은 확장자가 없다. 화면에 보일 파일 이름은 프론트 테마가 정한다

## 한계·다음 이슈

- 범위 밖: 프론트에만 있는 ECONOMY(경제), STOCK(주식), CEO(기업인발언)는 수집 키워드와 NewsData 분류값이 없어 넣지 않았다. 추가 여부는 12/24 이후 결정
- 카테고리 목록 캐시는 하지 않는다 (enum이라 DB 조회 없음)
- API 명세서 1번의 응답 예시와 설명을 fileName 확장자 없음으로 고쳐야 한다
