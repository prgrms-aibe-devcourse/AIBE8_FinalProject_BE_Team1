# #59 키워드와 구독 엔티티 추가

- 이슈: #59, 담당: 태민, 작성일: 2026-12-07

## 한 줄 요약

태깅, NewsData.io 요청 조건, 키워드 파일, 구독이 올라설 엔티티 2개(`Keyword`, `Subscription`)와 별칭 테이블, enum `KeywordType`, 리포지토리를 만들었다.

## 한 일

| 종류       | 내용                                                                                                                                                                                                              |
|------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| enum       | `KeywordType` — `COLLECT`(수집 키워드: NewsData.io 요청 조건, 이투데이 거르기, 카테고리 지정에 쓴다. 크레딧을 써서 적게 둔다), `MATCH`(대조용 키워드: 기사에 있으면 태그만 붙인다. 요청에 안 써서 많이 둬도 된다) |
| 엔티티     | `Keyword` — 키워드 단어, 종류, 카테고리. 단어와 별칭은 공백을 지운 소문자로 저장한다                                                                                                                              |
| 별칭       | `Keyword.aliases` — `@ElementCollection`으로 `keyword_alias` 테이블에 저장. 엔티티를 따로 만들지 않았다                                                                                                           |
| 엔티티     | `Subscription` — 회원이 구독한 키워드. 회원은 `memberId`(Long)로 가리킨다                                                                                                                                         |
| 리포지토리 | `KeywordRepository.findAllWithAliases()` — 키워드 전체를 별칭과 함께 쿼리 한 번에 조회. `SubscriptionRepository`는 기본 메서드만                                                                                  |
| 바뀐 것    | `ErrorCode` 뉴스, 키워드 구역에 `KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION` 추가                                                                                                                                     |
| 테스트     | `KeywordEntityTest`, `SubscriptionEntityTest` — 저장 후 조회, 단어, 별칭, 구독 중복 막힘, 전체 조회 쿼리 수                                                                                                       |

## 흐름

엔티티만 있는 이슈라 API 흐름은 없다. 아래는 키워드가 만들어지고 쓰이는 순서다.

```
시드 데이터로 Keyword 생성
 → 생성자에서 category가 ETC면 BusinessException (KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION, 400)
 → word를 공백 제거 소문자로 정리 ("Open AI" → "openai")
 → addAlias()로 별칭 추가, 같은 규칙으로 정리
 → 저장. 정리한 단어나 별칭이 이미 있으면 UNIQUE 위반, DataIntegrityViolationException

회원이 키워드를 구독
 → Subscription(memberId, keyword) 저장
 → 같은 회원이 같은 키워드를 또 구독하면 UNIQUE 위반, DataIntegrityViolationException
```

## 핵심 메서드

### `Keyword` 생성자와 `normalize()`

- 하는 일: 카테고리가 `ETC`면 막고, 단어를 공백 제거 소문자로 바꿔 저장한다. 별칭도 같은 `normalize()`를 거친다.
- 왜 ETC를 막는가: 기타(ETC)는 키워드의 카테고리가 아니라, 어느 키워드에도 안 걸린 TechCrunch 기사가 들어가는 기사 쪽 카테고리다(COLLECT-P23). 키워드가 ETC에 속하면 "키워드에
  걸렸는데 기타"가 돼서 규칙이 꼬인다.
- 왜 정리하는가: "AI", "ai", "A I"가 서로 다른 키워드로 갈라지지 않게 하기 위해서다. 갈라지면 구독과 태그가 나뉘고 UNIQUE도 못 막는다. 별칭도 같은 규칙으로 정리해야 태깅할 때 기사 제목을
  같은 규칙으로 정리해서 비교할 수 있다.
- 왜 엔티티에서 검사하는가: 지금 키워드는 시드 데이터로만 만들어서 요청 DTO가 없다. 그래서 엔티티가 마지막으로 막는다. 사용자 입력 DTO 검증은 구독 요청이 생기는 KEYWORD-P10에서 추가한다.

```java
if (category == ETC) {
    throw new BusinessException(ErrorCode.KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION);
}
this.word = normalize(word);
```

### `KeywordRepository.findAllWithAliases()`

- 하는 일: 키워드 전체와 별칭을 쿼리 한 번에 가져온다.
- 왜: 별칭은 지연 로딩이라 그냥 `findAll()` 후 별칭을 꺼내면 키워드 수만큼 쿼리가 더 나간다(N+1). `left join`이라 별칭이 없는 키워드도 빠지지 않는다.

```java
@Query("select k from Keyword k left join fetch k.aliases")
List<Keyword> findAllWithAliases();
```

### UNIQUE 제약 이름

- 하는 일: `uk_keyword_word`, `uk_keyword_alias_alias`, `uk_subscription_member_keyword`로 이름을 붙였다. 형식은 `uk_테이블_컬럼`.
- 왜: 이름을 안 주면 Hibernate가 `UK10ldsw20...` 같은 이름을 만든다. 이름이 있으면 중복 에러 로그
  (`Duplicate entry 'openai' for key 'keyword.uk_keyword_word'`)를 바로 읽을 수 있고, 예외에서 어떤 제약이 걸렸는지 구분할 수 있다. 뉴스 엔티티(#54)와
  방식도 같다.
- `word`는 `@Column(unique = true)`로는 이름을 못 붙여서 `@Table`로 옮겼다.

```java
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_keyword_word", columnNames = "word"))
```

## 헷갈리기 쉬운 것

- **`@ElementCollection`**(엔티티가 아닌 값 목록을 별도 테이블에 저장하는 기능): 별칭은 항상 키워드와 함께 쓰이고 따로 조회할 일이 없어서 엔티티 대신 썼다. 별칭 테이블은
  `BaseEntity`를 상속하지 않는다.
- **`getAliases()`**: `@Getter`가 있지만 직접 만들어서 수정할 수 없는 Set을 돌려준다. 별칭은 `addAlias()`로만 추가한다.
- **쿼리 수 테스트**: `@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")`로 이 테스트 클래스에서만
  Hibernate 통계(실행한 SQL 개수)를 켰다. 설정이 다른 테스트 클래스는 스프링 컨텍스트를 하나 더 띄워서 조금 느려진다.
- **로컬 DB의 예전 제약**: `ddl-auto: update`는 없는 것만 추가하고 지우지 않는다. 제약 이름을 바꾸기 전에 테스트를 돌렸다면 `keyword`, `keyword_alias`,
  `subscription` 테이블을 지우고 다시 만들어야 자동 이름 제약이 남지 않는다.

## 한계, 다음 이슈

- 같은 회원이 같은 키워드를 동시에 구독하는 경우는 지금 DB 제약만 막고, 예외를 응답으로 바꾸지 않았다. 구독 동시성 흐름을 정한 뒤 처리한다.
- 사용자 입력 검증(DTO `@NotBlank`, `@NotNull`)은 KEYWORD-P10에서 추가한다. 지금 `word`나 `alias`에 null이 들어오면 `normalize()`에서 NPE가 난다.
- FK 제약 이름은 뉴스 엔티티처럼 자동 이름으로 두었다.
- `keyword` 패키지에 엔티티 2개와 리포지토리 2개가 있다. 엔티티와 리포지토리가 더 늘어 복잡해지면 패키지를 나눈다.
- 다음 이슈: 시드 데이터(수집 키워드, 대조용 키워드, 별칭)와 앱 시작 때 키워드 메모리 로딩. 이어서 태깅과 카테고리 지정(COLLECT-03)
