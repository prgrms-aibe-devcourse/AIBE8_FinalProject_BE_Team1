# #217 뉴스, 키워드 도메인 엔티티 생성을 매퍼로 통일

- 이슈: #217, 담당: 태민, 작성일: 2026-12-18

## 한 줄 요약

news, keyword 서비스에서 `new`로 만들던 엔티티 네 개를 MapStruct 매퍼 메서드로 만들게 바꿨다. 동작은 바뀌지 않는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `NewsArticleService` — `new ArticleCategory(...)`, `new NewsTag(...)` → `NewsMapper.toArticleCategory`, `toNewsTag` |
| 바뀐 것 | `KeywordService.seed()` — `new Keyword(seed.word(), seed.type(), seed.category())` → `KeywordMapper.toKeyword(seed)` |
| 바뀐 것 | `SubscriptionService.subscribe()` — `new Subscription(memberId, keyword)` → `KeywordMapper.toSubscription` |
| 테스트 | `NewsMapperTest`, `KeywordMapperTest`에 매퍼 메서드 네 개 테스트 추가. 기존 테스트는 고치지 않음 |

## 흐름

```
서비스 → 매퍼.toXxx(입력)
       → MapStruct가 만든 구현이 엔티티의 public 생성자를 부름
            (정규화, ETC 거부 같은 규칙은 그대로 생성자 안에서 실행)
       → 서비스가 저장
```

## 핵심 메서드

### `KeywordMapper.toKeyword()`

- 하는 일: `KeywordSeed`의 word, type, category로 `Keyword` 생성자를 부른다. 별칭은 채우지 않는다.
- 왜: 별칭은 `Keyword.addAlias`를 거쳐야 정규화된다. 그래서 매퍼는 별칭을 건드리지 않고, 서비스가 지금처럼 `addAlias`로 넣는다 (#217 설계 결정 댓글).

```java
@Mapping(target = "aliases", ignore = true)
Keyword toKeyword(KeywordSeed seed);
```

### `NewsMapper.toArticleCategory()`, `toNewsTag()`

- 하는 일: 저장한 `NewsArticle`과 카테고리(또는 키워드 id)로 엔티티를 만든다.
- 왜: #207에서 `NewsArticle`을 `toNewsArticle`로 만들기로 하면서, 같은 서비스의 나머지 엔티티도 같은 방식으로 맞췄다. 입력이 두 개라 `source`에 입력 이름을 붙였다.

```java
@Mapping(target = "article", source = "newsArticle")
@Mapping(target = "category", source = "category")
ArticleCategory toArticleCategory(NewsArticle newsArticle, Category category);
```

## 헷갈리기 쉬운 것

- MapStruct의 생성자 선택: 엔티티에 public 생성자가 하나 있고 나머지(`@NoArgsConstructor(access = PROTECTED)`)가 public이 아니면, MapStruct는 그 public 생성자를 부른다. 그래서 엔티티는 고치지 않았다.
- 컬렉션 getter로 채우는 매핑: setter가 없어도 컬렉션을 돌려주는 getter가 있으면, MapStruct는 생성자를 부른 뒤 `getAliases().addAll(seed.aliases())`로 값을 채운다. `Keyword`가 바로 이 경우다.
  - `getAliases()`는 수정할 수 없는 Set이라 `UnsupportedOperationException`이 났다. `KeywordSeedTest`의 별칭 추가 테스트가 이것으로 실패했다.
  - 수정할 수 있는 Set이었다면 더 나빴다. 별칭이 `addAlias`의 `normalize`를 건너뛰고 들어갔을 것이다.
  - 그래서 `@Mapping(target = "aliases", ignore = true)`(이 대상 칸은 채우지 말라는 표시)를 붙였다. 경고를 덮으려는 게 아니고, 실제로 생기던 잘못된 매핑을 뺀 것이다. 컴파일 때 Unmapped 경고는 없었다.
  - `시드에_별칭이_있어도_키워드로_바꿀_때_별칭은_채우지_않는다` 테스트로 고정했다. ignore를 빼면 이 테스트가 실패한다.

## 한계·다음 이슈

- 이번에는 news, keyword의 네 곳만 바꿨다. collect, member, techfeed 같은 다른 도메인은 건드리지 않았다.
