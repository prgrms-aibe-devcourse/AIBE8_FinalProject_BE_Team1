# #228 NewsData 기사를 링크로 출처 간 중복 거르기

- 이슈: #228, 담당: 태민, 작성일: 2026-12-18

## 한 줄 요약

NewsData 기사를 저장하기 전에 같은 링크의 글이 article에 이미 있으면 저장하지 않고 중복으로 센다 (COLLECT-P37 2단계). 우리가 예전에 저장한 기사는 링크보다 guid로 먼저 구분해 #222의 멈춤 장치가 그대로 동작한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `NewsDataCollector.collectCategory` — 페이지마다 기사를 먼저 모두 정제하고 `articleService.findSavedGuids`로 저장된 guid를 한 번에 조회. 기사마다 guid 확인 뒤 `articleService.existsByLink`로 링크 확인 |
| 바뀐 것 | `NewsDataSkipReason.SAME_LINK`(중복) 추가 |
| 삭제 | `NewsDataArticleCleaner.removeTrackingParams()`와 그 테스트 5개. 한 번도 부르지 않던 메서드. 링크는 받은 그대로 비교하고 저장 |

## 흐름

```
페이지 응답
  → 기사를 모두 정제(clean)
  → articleService.findSavedGuids(sourceId, 그 페이지 기사들의 id)   페이지마다 한 번
  → 기사마다
       ① 거르기(filter). 걸리면 이유별로 세고 다음 기사
       ② guid가 저장된 guid에 있음 → ALREADY_SAVED(중복), 이 페이지 뒤 멈춤 표시
       ③ articleService.existsByLink(url) → SAME_LINK(중복), 멈추지 않음
       ④ articleSaver.save(...)   (#222 그대로. 안에서 guid를 다시 확인하고, 유니크 충돌도 처리)
  → 멈춤 표시가 있으면 REACHED_SAVED, 아니면 다음 페이지
```

| 순서 | 확인 | 결과 | 집계 | 카테고리 |
| --- | --- | --- | --- | --- |
| 1 | 거르기(요약, 링크, 발행 시각, RSS 언론사) | 저장 안 함 | 이유별 | 계속 |
| 2 | 그 페이지에서 조회한 저장된 guid에 있음 | 저장 안 함 | 중복(`ALREADY_SAVED`) | 그 페이지 뒤 멈춤 |
| 3 | 같은 링크의 글이 article에 있음 | 저장 안 함 | 중복(`SAME_LINK`) | 계속 |
| 4 | 둘 다 없음 | 저장 | 저장 | 계속 |

## 핵심 메서드

### `NewsDataCollector.collectCategory()`의 guid, 링크 확인

- 하는 일: 저장된 guid는 페이지 단위로 한 번에 조회하고, 링크는 기사마다 확인한다.
- 왜: 페이지 단위 `findSavedGuids`는 공통 RSS 수집기와 같은 방식이고, 기사마다 guid를 조회하지 않아 쿼리가 줄어든다 (#228 설계 결정 1).
- 링크 중복은 카테고리를 멈추지 않는다. 다른 출처 기사가 섞였다는 건 "여기부터 예전에 받은 구간"이라는 신호가 아니기 때문이다 (#228 설계 결정 2).

```java
if (savedGuids.contains(article.id())) {
    skipped.merge(NewsDataSkipReason.ALREADY_SAVED, 1, Integer::sum);
    reachedSaved = true;
    continue;
}
if (articleService.existsByLink(article.url())) {
    skipped.merge(NewsDataSkipReason.SAME_LINK, 1, Integer::sum);
    continue;
}
```

## 헷갈리기 쉬운 것

- 왜 링크보다 guid를 먼저 보나
  - 우리가 예전에 저장한 NewsData 기사도 article에 같은 링크로 들어 있다.
  - 링크부터 보면 그 기사가 `SAME_LINK`(다른 출처 중복)로 잡힌다. `SAME_LINK`는 멈추지 않으므로 이미 받은 구간에서도 다음 페이지를 계속 요청해 크레딧을 쓴다.
  - guid를 먼저 보면 우리 기사는 `ALREADY_SAVED`로 잡혀 #222의 멈춤(`REACHED_SAVED`)이 동작한다. 다른 출처 기사만 링크로 걸린다.
  - `우리가_예전에_저장한_기사는_같은_링크가_있어도_링크_중복이_아니라_이미_저장됨으로_세고_멈춘다` 테스트로 고정했다. 두 확인의 순서를 바꾸면 이 테스트가 실패한다.
- 페이지에서 guid를 미리 조회했는데 저장 서비스가 왜 또 확인하나: 조회와 저장 사이에 다른 실행이 같은 guid를 저장할 수 있다. `saveIfAbsent`의 재확인과 유니크 충돌 처리가 그 틈을 막는다.

## 한계·다음 이슈

- http/https, 끝의 `/`, `www` 같은 링크 정규화는 하지 않는다. 저장된 링크 전체를 같은 규칙으로 맞춰야 해서 공통 수집 쪽 변경이 필요하다.
- 정책 COLLECT-P16의 "원문 링크는 추적용 파라미터만 제거"를 "링크는 받은 그대로 저장하고 비교"로 바꿔야 한다.
- 실제 NewsData.io 호출로는 확인하지 않았다. 출처를 켠 뒤 확인한다.
