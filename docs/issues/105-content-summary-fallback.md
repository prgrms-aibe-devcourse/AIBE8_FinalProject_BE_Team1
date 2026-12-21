# #105 요약이 "…"뿐인 RSS 글은 본문으로 요약 만들기

- 이슈: #105 · 담당: 현정 · 작성일: 2026-12-19

## 한 줄 요약

정리한 요약이 비면 피드 본문을 같은 방식으로 정리해서 요약으로 저장한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| FeedItem | 본문 원문을 담는 `content` 칸을 추가했다. |
| RssReader | `summary`에는 요약 원문만 담고 `content`에는 첫 본문 원문을 담는다. 요약이 없을 때 본문을 요약에 넣던 처리를 뺐다. |
| SummaryCleaner | `clean(summary, content, maxLength)`를 추가했다. |
| RssCollector | 새 `clean()`을 부른다. |
| 테스트 | `SummaryCleanerTest`에 본문 대체 테스트 3개를 추가했다. `RssReaderTest`의 본문 대체 테스트는 지웠다. |

## 흐름

```text
RssReader.read(url)
  └─ FeedItem(summary = description 원문, content = 첫 본문 원문)
RssCollector.collect()
  └─ SummaryCleaner.clean(summary, content, maxLength)
       ├─ clean(summary, maxLength)가 null이 아님 → 그 요약을 쓴다
       └─ null (요약이 없음 · 공백뿐 · "…"뿐)
            └─ clean(content, maxLength) → 본문 앞부분을 요약으로 쓴다
                 └─ 본문도 비면 null → 지금처럼 저장하지 않고 skipped로 센다
```

## 핵심 결정

### RssReader는 요약과 본문을 나눠 담기만 한다

예전에는 요약이 null이면 `RssReader`가 본문을 요약 자리에 넣었다.
요약이 "…"뿐인 경우는 `RssReader`가 알 수 없어서 본문 대체를 다른 곳에서 한 번 더 해야 했다.
본문 대체 규칙을 한 곳에만 두려고 `RssReader`에서는 이 처리를 뺐다.

### 본문 대체는 SummaryCleaner에서 한다

`RssCollector`에서 대체하면 이 규칙을 스프링과 DB를 띄우는 `CollectServiceTest`로만 확인할 수 있다.
`SummaryCleaner`에 두면 문자열만 넣는 단위 테스트로 확인한다.
기존 `clean(html, maxLength)`는 그대로 두어서 `NewsDataArticleCleaner`는 바뀌지 않는다.

## 다른 사람이 쓰는 법

- RSS 수집은 바뀐 점 없이 그대로 쓴다.
- 요약과 본문을 함께 가진 다른 수집기는 `SummaryCleaner.clean(summary, content, maxLength)`를 부르면 같은 규칙을 쓴다.
- 요약 하나만 정리할 때는 지금처럼 `SummaryCleaner.clean(html, maxLength)`를 쓴다.

## 헷갈리기 쉬운 것

- 본문도 요약과 같은 규칙으로 정리한다. 태그를 지우고 출처의 `summaryMaxLength`에서 자르고 한 글자짜리 말줄임표(…)를 붙인다.
- 요약이 정상인 글은 본문을 정리하지 않는다.
- 같은 이름에 매개변수만 다른 `clean()`이 두 개 있다. 이것을 오버로딩이라고 한다.

## 한계·다음 이슈

- 본문 앞부분을 그대로 쓰므로 인사말("안녕하세요. 인프랩 ○○○입니다.")로 시작하는 요약이 많다. 인프랩의 정상 요약도 같은 인사로 시작한다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 670개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 요약이 "…"뿐인 글 | 테스트 · 인프랩 실제 본문 | 본문 첫 문장으로 시작하는 150자 요약 · 태그 없음 |
| 요약이 null인 글 | 테스트 | 본문으로 요약을 만듦 |
| 요약과 본문이 모두 빈 글 | 테스트 | null |
| 실제 인프랩 피드 51개 | 임시 테스트로 `CollectService.collect()` 실행 뒤 지움 (2026-12-19) | `SUCCESS` · 저장 51 · 중복 0 · 버림 0 |
| 요약이 "…"뿐이던 15개 | 위 수집 결과를 피드 원문 제목과 대조 | 15개 모두 저장 · 요약 길이 149~150자 · 요약이 null인 글 없음 |

이슈를 올린 2026-12-09에는 같은 피드 51개 중 15개가 요약이 "…"뿐이라서 버려졌다.
