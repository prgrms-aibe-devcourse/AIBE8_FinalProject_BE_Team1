# #54 뉴스 엔티티와 enum 추가

- 이슈: #54, 담당: 태민, 작성일: 2026-12-07

## 한 줄 요약

뉴스 수집, 목록, 구독이 올라설 엔티티 4개(`NewsArticle`, `NewsEvent`, `ArticleCategory`, `NewsTag`)와 enum 2개(`Category`, `Block`), 리포지토리를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| enum | `Category` — 카테고리 파일 6개 (AI, DEV, SECURITY, BIGTECH, STARTUP, ETC) |
| enum | `Block` — 카테고리 파일 안의 두 영역. `REALTIME`(`실시간_뉴스`, RSS), `NEWS`(`뉴스`, NewsData.io) |
| 엔티티 | `NewsArticle` — 공통 글(article)에 1:1로 붙는 뉴스 정보. 사건, 블록, 대표 여부, 언론사, 발행 시각 |
| 엔티티 | `NewsEvent` — 같은 사건으로 묶인 기사 모음. 블록과 대표 기사 제목 명사 |
| 엔티티 | `ArticleCategory` — 기사와 카테고리 연결. 한 기사가 여러 카테고리에 보일 수 있다 |
| 엔티티 | `NewsTag` — 기사에 걸린 키워드 기록. 구독 화면이 이 테이블을 조회한다 |
| 리포지토리 | 엔티티마다 하나씩 4개. 조회 메서드는 쓰는 기능 이슈에서 추가한다 |
| 테스트 | `NewsEntityTest` — 저장 후 조회, 같은 기사에 같은 카테고리나 같은 키워드가 두 번 저장되지 않는지 |

## 흐름

엔티티만 있는 이슈라 API 흐름은 없다. 아래는 기사 하나가 들어왔을 때 테이블이 만들어지는 순서다 (수집 이슈에서 구현).

```
공통 수집이 article 저장 (현정)
 → NewsArticle 생성 (PK = article.id, 대표 여부 true로 시작)
 → ArticleCategory 저장 (걸린 카테고리마다 한 줄)
 → NewsTag 저장 (걸린 키워드마다 한 줄)
 → 사건 묶기에서 NewsEvent에 연결 (event_id는 그 전까지 null)

같은 기사에 같은 카테고리, 같은 키워드를 또 넣으면
 → UNIQUE 제약 위반, DataIntegrityViolationException
```

## 핵심 메서드

### `NewsArticle` 생성자

- 하는 일: article의 id를 그대로 PK로 받고, 대표 여부를 true로 시작한다.
- 왜: 뉴스 정보는 공통 글에 1:1로 붙는 확장 정보라 같은 id를 쓴다. 묶이지 않은 기사는 혼자인 사건의 대표 기사라서 처음에는 모두 대표다.

```java
@Id
private Long articleId;

this.isRepresentative = true;
```

### `ArticleCategory`, `NewsTag`의 대리키와 UNIQUE

- 하는 일: 연결 테이블에 `id`를 PK로 두고, 두 컬럼 쌍에 UNIQUE를 건다.
- 왜: 처음에는 `(category, article_id)`를 복합키로 설계했다. 복합키는 JPA에서 아이디 클래스, equals와 hashCode, `@MapsId`가 필요하고, id를 직접 넣어서 save할 때 SELECT가 한 번 더 나간다. 그래서 팀 규칙대로 대리키를 두고 중복은 UNIQUE로 막았다. UNIQUE 컬럼 순서를 조회 조건 순서(`category`, `keyword_id`가 앞)에 맞춰서 인덱스 역할도 그대로 한다.

```java
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uk_article_category_category_article",
        columnNames = {"category", "article_id"}))
```

### `NewsTag`의 `keywordId`

- 하는 일: 키워드를 엔티티 연관관계가 아니라 `Long keywordId`로 들고 있다.
- 왜: Keyword는 다른 패키지(`keyword`)라서 엔티티로 묶지 않고 id로 가리킨다 (이슈 #54). 태깅도 구독 조회도 키워드 id만 쓴다.

## 헷갈리기 쉬운 것

- **id를 직접 넣는 엔티티의 save**: `NewsArticle`은 id를 직접 넣어서 Spring Data가 새 엔티티인지 모른다. 그래서 `save()`가 persist 대신 merge로 가고, INSERT 전에 SELECT가 한 번 나간다. 저장 결과는 `save()`가 돌려준 객체를 써야 한다.
- **`saveAndFlush`로 중복 테스트**: `save()`만 하면 INSERT가 트랜잭션 끝까지 미뤄져서 UNIQUE 위반이 테스트 안에서 안 터진다.

## 한계, 다음 이슈

- `NewsArticle` 저장 전 SELECT는 `Persistable`로 없앨 수 있다. 수집량을 보고 정한다.
- `Category`의 화면 이름과 파일 이름 필드는 카테고리 파일 이슈(NEWS-01)에서 추가한다.
- 목록 인덱스 `(block, is_representative, published_at)`는 목록 조회 이슈(NEWS-02)에서 `@Table`로 건다.
- `NewsArticle`을 사건에 연결하는 메서드는 사건 묶기 이슈(COLLECT-04)에서 만든다.
- `NewsdataCollectDetail`은 후순위(COLLECT-P20)라 이번에 만들지 않았다.
- 다음 이슈: keyword 엔티티 (`Keyword`, `KeywordType`, `Subscription`)
