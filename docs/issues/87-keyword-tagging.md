# #87 키워드 태깅과 카테고리 지정 매처

- 이슈: #87, 담당: 태민, 작성일: 2026-12-08

## 한 줄 요약

앱이 뜰 때 키워드와 별칭을 메모리에 올리고, 기사 제목과 요약에서 걸린 키워드, 카테고리, 수집 키워드 적중 여부를 찾는 매처를 만들었다 (COLLECT-03).

## 한 일

| 종류      | 내용                                                                                                                  |
|-----------|-----------------------------------------------------------------------------------------------------------------------|
| 새 클래스 | `KeywordMatcher` — 키워드 목록을 받아 비교용 정규식을 미리 만들고, `match(title, summary)`로 걸린 키워드를 찾는다     |
| 새 클래스 | `KeywordMatchResult` — 매처 결과. 걸린 키워드 id(`keywordIds`), 카테고리(`categories`), 수집 키워드 적중(`hasCollectKeyword`) |
| 바뀐 것   | `KeywordSeeder` → `KeywordInitializer` — 시드를 넣은 뒤 매처까지 올려서 이름을 바꿨다                                 |
| 바뀐 것   | `KeywordService` — `loadMatcher()`(매처를 메모리에 올림), `match()`(뉴스 쪽이 부르는 입구) 추가                        |
| ErrorCode | `KEYWORD_TERM_DUPLICATED_EXCEPTION` — 단어나 별칭 하나가 키워드 두 개를 가리킬 때                                     |
| 테스트    | `KeywordMatcherTest` — 띄어 쓴 단어, 영어 별칭, 조사, 오픈AI, SAID, 대조용 키워드 카테고리, 이투데이 통과 여부, 중복 단어 |
| 테스트    | `KeywordMatcherLoadTest` — 앱이 뜨면 매처가 올라가 있음, DB에 중복 별칭이 있으면 매처를 올리지 못함                     |

## 흐름

```
앱 시작
 → KeywordInitializer.run()
      ① KeywordService.seed(KeywordSeeds.ALL)
      ② KeywordService.loadMatcher()
           → findAllWithAliases()로 키워드와 별칭을 한 번 읽는다
           → new KeywordMatcher(keywords)
                ⓐ 검색 단어(정리된 단어 + 별칭)가 키워드 두 개를 가리키면 BusinessException, 앱 시작 실패
                ⓑ 검색 단어마다 정규식 패턴을 만들어 둔다

기사 처리 (COLLECT-01에서 연결)
 → KeywordService.match(title, summary)
 → KeywordMatcher.match()
      ① 제목과 요약을 따로 비교한다 (요약이 null이면 제목만)
      ② 걸린 키워드의 id, 카테고리, 수집 키워드가 하나라도 있는지를 돌려준다
```

## 핵심 메서드

### `CompiledKeyword.toPattern()` (`KeywordMatcher` 안의 record)

- 하는 일: 검색 단어 하나를 정규식으로 바꾼다. 글자 사이에 공백이 있어도 걸리게 하고, 한글이 없는 단어는 앞뒤에 영문자나 숫자가 없어야 걸린다.
- 왜 공백을 무시하는가: 키워드는 공백을 지운 값(`투자유치`, `skhynix`)으로 저장돼 있다. 기사의 "투자 유치", "SK hynix"도 잡으려면 공백을 무시해야 한다. 기사에서 공백을 지우는 대신 패턴에서 허용해서 원문이 남고, 영어 단어 경계를 판정할 수 있다.
- 왜 `\b`를 쓰지 않는가: Java의 `\b`는 한글도 단어 글자로 봐서 "AI가"를 놓친다. 영문자와 숫자만 경계로 막아서 "AI가", "오픈AI"는 걸리고 "SAID"는 걸리지 않는다.

```java
String lettersAllowingSpaces = searchWord.codePoints()
        .mapToObj(Character::toString).map(Pattern::quote)
        .collect(joining(SPACES_BETWEEN_LETTERS));
if (containsKorean(searchWord)) return Pattern.compile(lettersAllowingSpaces, CASE_INSENSITIVE | UNICODE_CASE);
return Pattern.compile(NO_ENGLISH_LETTER_OR_DIGIT_BEFORE + lettersAllowingSpaces + NO_ENGLISH_LETTER_OR_DIGIT_AFTER, CASE_INSENSITIVE);
```

### `KeywordMatcher.validateNoSharedSearchWords()`

- 하는 일: 모든 검색 단어를 Map 하나에 모아, 같은 검색 단어가 다른 키워드를 가리키면 예외를 던진다.
- 왜: 단어(`keyword`)와 별칭(`keyword_alias`)은 다른 테이블이라 DB UNIQUE가 서로를 막지 못한다. 겹치면 한 단어가 두 키워드에 태그되므로 앱 시작에서 바로 드러나게 했다.

```java
Long existingKeywordId = keywordIdBySearchWord.putIfAbsent(searchWord, keyword.getId());
if (existingKeywordId != null && !existingKeywordId.equals(keyword.getId())) {
    throw new BusinessException(ErrorCode.KEYWORD_TERM_DUPLICATED_EXCEPTION, Map.of("term", searchWord));
}
```

### `KeywordMatcher.match()`

- 하는 일: 걸린 키워드의 id, 카테고리, 수집 키워드 적중 여부를 돌려준다.
- 왜 카테고리는 대조용 키워드로도 정하는가: 카테고리는 모든 출처에서 수집 키워드와 대조용 키워드 둘 다로 정한다. 반면 이투데이를 뉴스로 만들지(COLLECT-P07)는 수집 키워드만 본다. 묻는 질문이 달라서 기준이 다른 것은 의도한 것이다.
- 왜 제목과 요약을 따로 비교하는가: 합쳐서 비교하면 제목 끝 글자와 요약 첫 글자가 이어져서 잘못 걸릴 수 있다.

## 다른 사람이 쓰는 법

- 뉴스 쪽은 `KeywordService.match(title, summary)`만 부른다. 요약은 null이어도 된다.
- 매처는 걸린 카테고리만 돌려준다. 아무것도 안 걸린 기사를 기타(ETC)로 보낼지는 출처마다 달라서 부르는 쪽이 정한다 (TechCrunch만 기타, COLLECT-P23).
- 이투데이 기사를 뉴스로 만들지는 `hasCollectKeyword()`로 판단한다.

## 헷갈리기 쉬운 것

- **`(?<!X)`, `(?!X)`**(부정 전후방 탐색): 바로 앞(뒤) 글자가 X가 아니어야 한다는 조건만 보고, 그 글자는 매칭 결과에 넣지 않는다.
- **`Pattern.quote`**: 검색 단어에 정규식 특수문자가 있어도 글자 그대로 비교하게 감싼다.
- **`ReflectionTestUtils.setField`**: 테스트에서 setter가 없는 `id`에 값을 넣는다. DB 없이 키워드 id를 정하려고 썼다.

## 한계, 다음 이슈

- 공백을 무시해서 "오늘의 집값"이 `오늘의집` 같은 키워드에 걸리는 오탐이 생길 수 있다. 공백이 든 키워드가 지금 2개뿐이라 범위가 좁고, 실제 기사로 보고 조정한다.
- 정책 KEYWORD-P01의 "대조용 키워드는 태그만 붙인다"는 "요청과 이투데이 거르기에는 쓰지 않는다"로 고칠 예정이다. 이번 구현은 고친 뜻을 따른다.
- 매처는 `ApplicationRunner`에서 올라간다. 로그의 `Started` 뒤에 돌기 때문에 그 사이 스케줄러나 수집 끝 알림이 `match()`를 부르면 매처가 아직 없다. 지금은 부르는 곳이 없고, COLLECT-01에서 알림을 받을 때 막는 방법을 정한다.
- 예외 `errors`의 키와 ErrorCode 이름에 `term`이 남아 있다. 응답 값이 바뀌어서 이번에는 두었다.
- 키워드 24개 시드로 실제 기사를 돌려 본 적은 없다. 첫 주 수집 후 목록과 함께 확인한다 (COLLECT-P33).
- 다음 이슈: 수집 끝 알림을 받아 `news_article`을 만들고, 매처 결과로 `article_category`와 `news_tag`를 저장한다 (COLLECT-01).
