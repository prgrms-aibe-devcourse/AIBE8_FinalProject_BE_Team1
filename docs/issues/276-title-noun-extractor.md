# #276 기사 제목 명사 추출기 (COLLECT-04 준비)

- 이슈: #276, 담당: 태민, 작성일: 2026-12-22

## 한 줄 요약

사건 묶기(COLLECT-04)에서 쓸, 기사 제목을 명사 집합으로 바꾸는 `TitleNounExtractor`를 Lucene Nori로 만들었다. 저장 흐름에는 아직 붙이지 않았다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `TitleNounExtractor.extract(title)`: 제목을 정리하고 Nori로 분석해 일반 명사, 고유 명사, 영어만 `Set<String>`으로 돌려준다 |
| 의존성 | `build.gradle`에 `org.apache.lucene:lucene-analysis-nori:10.6.1` |
| 테스트 | `TitleNounExtractorTest`: 스프링 없이 인스턴스 하나로 16개 |

## 흐름

```
extract(title)
  → clean(title)
       ① NFKC 정규화           (전각 ＡＩ → AI)
       ② 대괄호 덩어리 지우기   ([2026 하반기 혁신상품 대상], 【..】, 제목 뒤 꼬리표도)
       ③ 글자, 숫자, 공백 말고 모두 공백으로 (따옴표, 말줄임표, 가운뎃점)
  → analyzer.tokenStream()     (Nori 분석, NNG NNP SL 말고는 Nori가 버림, 영어는 소문자로)
  → 2글자 이상이고 불용어(속보, 단독, 종합, 기자, 오늘, 관련, 발표)가 아닌 것만 모음
  → 명사 집합 (빈 제목이나 특수문자만 있으면 빈 집합)
```

## 핵심 메서드

### `TitleNounExtractor()` 생성자

- 하는 일: 분석기를 한 번 만들어 빈 하나에서 공유한다.
- 왜: 사전은 생성자가 아니라 첫 분석 때 읽는다(약 0.24초, 생성자는 2ms). 이 추출기는 NewsData 수집 배치에서만 불릴 예정이라 기다리는 사용자가 없으므로 미리 읽지 않는다.

```java
this.analyzer = new KoreanAnalyzer(
        null, KoreanTokenizer.DecompoundMode.NONE, EnumSet.complementOf(EnumSet.copyOf(NOUN_TAGS)), false);
```

### `TitleNounExtractor.extract(title)`

- 하는 일: TokenStream을 호출마다 새로 받아 명사를 모은다.
- 왜: Analyzer는 스레드마다 TokenStream을 따로 쓰므로 빈 하나를 여러 스레드가 함께 써도 된다 (8 스레드 x 100번 테스트). TokenStream은 try-with-resources로 닫아야 같은 스레드의 다음 호출이 된다.

```java
try (TokenStream stream = analyzer.tokenStream("title", clean(title))) {
    CharTermAttribute term = stream.addAttribute(CharTermAttribute.class);
    stream.reset();
    while (stream.incrementToken()) { ... }
    stream.end();
}
```

## 다른 사람이 쓰는 법

- `TitleNounExtractor`를 주입받아 `extract(title)`을 부른다. 같은 제목이면 결과가 항상 같다.
- 두 제목의 공통 명사를 보려면 결과 집합끼리 `retainAll`한다. 몇 %면 같은 사건인지는 아직 정하지 않았다 (사건 묶기 이슈).

## 헷갈리기 쉬운 것

- **KoreanAnalyzer 세 번째 인자는 "버릴 품사"다**: 남길 품사를 넘기면 정반대로 동작한다. 그래서 `EnumSet.complementOf(NOUN_TAGS)`로 남길 품사의 반대를 넘긴다.
- **TokenStream 순서는 reset → incrementToken → end → close**: reset 없이 incrementToken을 부르면 `IllegalStateException: TokenStream contract violation: reset()/close() call missing`이 난다. close하지 않고 같은 스레드에서 다시 tokenStream을 받으면 `IllegalStateException: TokenStream contract violation: close() call missing`이 난다. 둘 다 직접 실행해서 확인했다.
- **NFD와 NFKC**: NFD는 한글 한 글자를 자모로 나눈다 ("반도체" 3글자 → 7글자). 이걸 Nori에 넣으면 형태소 분석이 되지 않고 자모 그대로 나와서, 보통 "반도체"와 같은 말로 보지 않는다. NFKC는 한글을 합친 모양으로 두고, 전각 영어와 숫자만 반각으로 바꾼다.
- **복합 명사 모드**: "삼성전자 반도체공장 증설"을 넣으면 이렇게 나온다.

| 모드 | 결과 |
| --- | --- |
| NONE (선택) | 삼성전자, 반도체, 공장, 증설 |
| DISCARD (Nori 기본) | 삼성, 전자, 반, 도체, 공장, 증설 |
| MIXED | 삼성전자, 삼성, 전자, 반도체, 반, 도체, 공장, 증설 |

NONE은 사전에 복합어로 올라 있는 말(삼성전자, 반도체)만 그대로 둔다. 사전에 없는 "반도체공장"은 처음부터 사전 단어 둘로 잘려서 모드와 상관없이 나뉜다.

## 한계·다음 이슈

- 사전에 없는 붙여 쓴 복합어는 나뉜다. 현대차증권 → 현대차, 증권. 반도체공장 → 반도체, 공장.
- 사전에 없는 이름이 잘리거나 빠진다. 엔비디아 → 비디아, 우리은행 → 은행. 달파, 크리니티, 써팀은 사라진다. 달파는 달(한 글자)과 파(동사)로, 크리니티는 크(형용사), 리니(어미), 티(한 글자)로, 써팀은 써(동사)와 팀(한 글자)으로 잘린다.
  - 똑같이 잘리는 건 두 제목에서 같은 조각이 나와서 묶기에 영향이 없다.
  - 사라지는 이름 때문에 "투자 유치"처럼 흔한 말만 남은 다른 회사 기사가 묶일 수 있다. 사건 묶기 기준에서 다룬다.
- 사전에 없는 이름은 앞말에 따라 다르게 잘린다. 크리니티는 단독이면 크리, 니티로 남고, 말머리 뒤에서는 형용사와 어미로 잘려 사라진다. 같은 사건의 두 제목에서 이름이 한쪽에만 남아 겹침이 줄 수 있다. 12/24 사용자 사전 후보.
- 이상하게 잘린 단어 (사용자 사전 후보, 12/24 점검): 플랫폼 → 플랫, 경과원 → 경과, 메가스피드 → 스피드, 중앙대 → 중앙, 아이티원 → 아이, 네이버페이 → 네이버, 페이, 오픈AI → 오픈, ai, 시리즈A → 시리즈
- 사용자 사전은 없다. 실제 제목에서 잘못 잘리는 단어가 쌓이면 넣는다.
- 소괄호 안 내용은 지우지 않는다. "(종합)"은 불용어로만 빠지고, 다른 소괄호 안 명사는 남는다.
- 저장 흐름에는 아직 붙지 않았다. 사건 묶기 이슈에서 붙인다.
