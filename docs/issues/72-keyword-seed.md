# #72 키워드 시드 데이터 추가

- 이슈: #72, 담당: 태민, 작성일: 2026-12-07

## 한 줄 요약

앱이 뜰 때 수집 키워드, 대조용 키워드, 별칭 임시 목록을 DB에 넣는 시드를 만들었다. 여러 번 실행해도 중복으로 들어가지 않고, 기존 키워드에 새 별칭만 추가된다.

## 한 일

| 종류      | 내용                                                                                                                     |
|-----------|--------------------------------------------------------------------------------------------------------------------------|
| 새 클래스 | `KeywordSeeder` — `ApplicationRunner`. 앱이 뜬 뒤 `KeywordService.seed()`를 한 번 부른다                                 |
| 새 클래스 | `KeywordService` — 키워드 도메인의 첫 서비스. 지금은 `seed()`만 있다                                                     |
| 새 클래스 | `KeywordSeed` — 시드 한 줄(단어, 종류, 카테고리, 별칭)을 담는 record. `collect()`, `match()`로 만든다                    |
| 새 클래스 | `KeywordSeeds` — 임시 시드 목록. 수집 키워드 22개(서비스 정책 카테고리 표 예시), 대조용 키워드 2개(`앤트로픽`, `현대차`) |
| 바뀐 것   | `Keyword.normalize()` — `private`을 빼서 같은 패키지의 서비스가 시드 단어를 같은 규칙으로 정리해 찾을 수 있게 했다       |
| 테스트    | `KeywordSeedTest` — 시드가 정리된 단어와 별칭으로 들어감, 다시 실행해도 늘지 않음, 새 별칭만 추가됨                      |
| 테스트    | `KeywordEntityTest`, `SubscriptionEntityTest` — 시드와 겹치지 않게 단어를 `testword`, `testalias` 등으로 바꿨다          |

## 흐름

```
앱 시작 (테스트에서 스프링이 뜰 때도 같다)
 → KeywordSeeder.run()
 → KeywordService.seed(KeywordSeeds.ALL)
      ① findAllWithAliases()로 기존 키워드를 한 번에 읽어 단어 기준 Map으로 만든다
      ② 시드 단어를 Keyword.normalize()로 정리해 Map에서 찾는다
      ③ 없으면 new Keyword(...)로 저장한다 (카테고리가 ETC면 BusinessException, 앱 시작 실패)
      ④ 있으면 기존 키워드를 그대로 쓴다. 종류와 카테고리는 바꾸지 않는다
      ⑤ 별칭을 addAlias()로 넣는다. 이미 있는 별칭은 Set이 무시하고 새 별칭만 INSERT된다
 → 시드 목록 안에서 정리 후 같은 단어나 같은 별칭이 겹치면 UNIQUE 위반, 앱 시작 실패
```

## 핵심 메서드

### `KeywordService.seed()`

- 하는 일: 없는 키워드는 만들고, 있는 키워드에는 새 별칭만 더한다.
- 왜 `ApplicationRunner`로 넣는가: `Keyword` 생성자를 거쳐야 정리 규칙(공백 제거 소문자)과 ETC 검사를 그대로 받는다. `data.sql`은 이 규칙을 건너뛰고, MySQL에서
  실행하려면 팀 공통 설정(`spring.sql.init.mode`)도 바꿔야 한다.
- 왜 새 별칭까지 추가하는가: 키워드 최종 목록은 첫 주 수집 후 확정한다(COLLECT-P33). 목록을 고치고 재시작하면 별칭 변경도 반영되게 했다.
- 왜 기존 키워드를 한 번에 읽는가: 시드마다 단어로 조회하면 시드 수만큼 쿼리가 나간다. `findAllWithAliases()` 한 번으로 키워드와 별칭을 모두 가져온다.

```java
Keyword keyword = existing.get(Keyword.normalize(seed.word()));
if (keyword == null) {
    keyword = keywordRepository.save(new Keyword(seed.word(), seed.type(), seed.category()));
}
seed.aliases().forEach(keyword::addAlias);
```

### `KeywordSeeds.ALL`

- 하는 일: 카테고리 5개의 임시 키워드 목록.
- 왜 자바 상수인가: `KeywordType`, `Category`를 타입으로 쓰니 오타가 컴파일에서 잡힌다. 파일로 두면 읽는 코드가 늘고 오타는 실행해야 안다.
- 왜 삼성전자, SK하이닉스가 수집 키워드인가: 수집 키워드는 태그와 구독도 대조용 키워드처럼 쓸 수 있다. 대조용으로 두면 다른 수집 키워드가 없는 이투데이 기사가 걸러진다(COLLECT-P07). 서비스 정책
  카테고리 표도 빅테크 수집 키워드로 적고 있다.
- 한국 기사에서 가장 흔한 표기를 단어로, 나머지 표기는 별칭으로 둔다(COLLECT-P22).
- AI, LLM, AWS, TSMC가 영어 단어인 이유: 한국 기사도 한글 표기(인공지능, 거대언어모델, 아마존웹서비스)보다 영어 약어를 더 많이 쓰고, TSMC는 한글 표기가 거의 없다.

```java
collect(BIGTECH, "SK하이닉스", "하이닉스", "SK hynix"),
match(AI, "앤트로픽", "앤스로픽", "Anthropic"),
```

## 다른 사람이 쓰는 법

- 이 브랜치를 받으면 앱이나 테스트를 처음 띄울 때 로컬 DB에 시드 키워드 24개, 별칭 13개가 들어간다. 시드는 테스트 트랜잭션 밖에서 돌아서 테스트가 끝나도 남는다.
- 테스트에서 키워드를 저장할 때는 시드에 없는 단어를 쓴다. 시드와 같은 단어나 별칭을 저장하면 UNIQUE에 걸린다.

## 헷갈리기 쉬운 것

- **`ApplicationRunner`**(스프링이 빈을 모두 준비한 뒤 `run()`을 한 번 불러 주는 인터페이스): 이 저장소에서 처음 쓴다. `@SpringBootTest`가 스프링을 띄울 때도 불린다.
- **`String... aliases`**(가변 인자): 0개 이상을 콤마로 넘기면 배열로 받는다. 별칭이 없으면 `collect(AI, "LLM")`처럼 안 쓰면 된다.
- **별칭 Set의 INSERT**: `@ElementCollection`이 `Set`이라 이미 있는 값을 `add`해도 바뀐 게 없다. Hibernate는 새로 들어온 별칭만 INSERT한다.

## 한계, 다음 이슈

- 목록은 임시다. 첫 주 수집 후 확정되면 `KeywordSeeds`만 고친다(COLLECT-P33).
- 목록에서 키워드를 지우거나 종류, 카테고리를 바꿔도 DB에는 반영되지 않는다. 필요하면 그때 정한다.
- `KeywordSeeder.run(ApplicationArguments args)`에 IntelliJ null 경고가 뜬다. Spring 7이 `ApplicationRunner`에 JSpecify null 표시를
  붙여 놔서 생기고, 동작에는 영향이 없다. 한 클래스에만 `@NullMarked`를 붙이면 패턴이 갈라져서 이번에는 두고, 리팩토링 단계에서 패키지 단위로 붙일지 팀과 정한다.
- 앱 시작 때 키워드를 메모리에 올리는 일은 태깅과 카테고리 지정 이슈(COLLECT-03)에서 한다.
- 다음 이슈: 태깅과 카테고리 지정(COLLECT-03). 앱 시작 때 키워드와 별칭을 메모리에 올리고, 기사 제목과 요약에서 걸린 키워드와 카테고리를 찾는다
