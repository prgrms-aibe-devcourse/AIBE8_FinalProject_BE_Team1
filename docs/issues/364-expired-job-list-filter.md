# #364 마감 지난 채용공고가 목록에 나오는 문제

- 이슈: #364 · 담당: 지웅 · 작성일: 2026-12-24

## 한 줄 요약

채용공고 파일을 조회할 때 마감 시각이 지난 공고를 빼고 준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `JobPostingRepository` — `findIdsByCategoryAndExperienceLevels()`에 마감 조건 추가 |
| 바뀐 것 | `JobPostingService` — `getPostingFile()`이 서울의 지금 시각을 넘김 |
| 바뀐 것 | `JobPostingControllerDocs` — 마감이 지난 공고는 주지 않는다는 설명 추가 |
| 바뀐 것 | `JobPostingFileTest` — 고정 날짜였던 기준 마감일을 실행하는 날의 다음 날로 바꿈 |

## 흐름

```
채용공고 파일 조회 → JobPostingService.getPostingFile(직군, 경력)
                      틀린 직군·경력이면 400 INVALID_JOB_FILTER
                  → JobPostingRepository.findIdsByCategoryAndExperienceLevels(…, 서울의 지금, 200개)
                      마감이 지난 공고를 뺀 뒤, 마감일이 가까운 순으로 200개
                  → 지역 구역으로 묶어서 응답
```

## 핵심 메서드

### `JobPostingRepository.findIdsByCategoryAndExperienceLevels()`

- 하는 일: 직군과 경력이 맞고 마감이 지나지 않은 공고의 id를 마감일이 가까운 순으로 고른다.
- 왜: 마감이 지난 공고는 새벽 4시 정리(#346) 전까지 DB에 남아 있다. 마감일이 가장 이르므로 목록 맨 위에 나오고, 200개 제한도 차지했다.

```java
and (p.deadline is null or p.deadline >= :now)
order by p.deadline asc nulls last, p.id asc
```

## 헷갈리기 쉬운 것

- 상시채용은 `deadline`이 NULL이다. NULL과 비교한 결과는 참이 아니므로 `p.deadline >= :now`만 쓰면 상시채용도 빠진다. 그래서 `is null` 조건을 함께 쓴다.
- 마감 시각이 지금과 똑같은 공고는 준다. 정리(#346)도 `deadline < cutoff`인 공고만 지우므로 두 기준이 같다.

## 한계·다음 이슈

- 마감일만 있는 공고를 그날 00:00으로 저장하면 마감 당일에도 목록에서 빠진다. 사람인 수집기를 만들 때 그날 23:59:59로 저장해야 한다.
