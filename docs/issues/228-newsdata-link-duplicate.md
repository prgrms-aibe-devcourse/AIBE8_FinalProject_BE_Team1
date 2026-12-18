# #228 NewsData 링크 추적 파라미터 제거 메서드 삭제

- 이슈: #228, 담당: 태민, 작성일: 2026-12-18

## 한 줄 요약

한 번도 부르지 않던 `NewsDataArticleCleaner.removeTrackingParams()`와 그 테스트를 지웠다. NewsData 링크는 받은 그대로 저장한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 삭제 | `NewsDataArticleCleaner.removeTrackingParams()`와 쓰지 않게 된 import |
| 삭제 | `NewsDataArticleCleanerTest`의 `removeTrackingParams` 테스트 5개. 나머지 정제 테스트 10개는 그대로 |

## 왜 지웠나

- 링크는 받은 그대로 저장한다. RSS 출처도 받은 그대로 저장해서 양쪽 규칙이 같다 (COLLECT-P16).
- 12/14 실제 NewsData 응답에서 `utm_` 파라미터는 0건이었다.

## 한계·다음 이슈

- 처음에는 이 이슈에서 링크로 출처 간 중복을 거르는 2단계(`existsByLink`)도 넣었다. 하지만 하지 않기로 하고 되돌렸다 (#228 설계 결정 변경 댓글).
  - RSS 뉴스 출처는 이투데이와 TechCrunch뿐이고, 이 두 곳은 거르기 1단계(도메인)가 이미 막는다.
  - 막을 대상이 거의 없는데 기사마다 쿼리가 하나씩 늘어난다. 필요해지면 그때 추가한다.
- 다른 도메인 글과 겹치는 드문 중복은 들어올 수 있다.
