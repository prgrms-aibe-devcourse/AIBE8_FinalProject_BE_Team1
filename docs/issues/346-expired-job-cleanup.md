# #346 마감 지난 채용공고 정리

- 이슈: #346 · 담당: 지웅 · 작성일: 2026-12-24

## 한 줄 요약

매일 새벽 4시에 마감 시각이 지난 채용공고를 직군·지역과 함께 지운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `JobPostingCleanupScheduler` — 매일 새벽 4시에 정리를 시작하고 지운 개수를 로그로 남긴다 |
| 바뀐 것 | `JobPostingService` — `deleteExpiredPostings()` 추가 |
| 바뀐 것 | `JobPostingRepository` — 직군, 지역, 공고를 지우는 벌크 DELETE(여러 줄을 한 번에 지우는 쿼리) 3개 추가 |
| 바뀐 것 | `README.md` — GeekNews 수집 방법 표기를 RSS에서 Atom으로 고침 |

## 흐름

```
매일 04:00 → JobPostingCleanupScheduler.deleteExpiredPostings()   기준 시각 = 서울의 지금
          → JobPostingService.deleteExpiredPostings(cutoff)      한 트랜잭션
               ① 마감이 지난 공고의 직군 삭제
               ② 마감이 지난 공고의 지역 삭제
               ③ 마감이 지난 공고 삭제 (중간에 실패하면 ①②도 되돌린다)
          → 지운 공고 수를 로그로 남긴다
```

## 핵심 메서드

### `JobPostingService.deleteExpiredPostings()`

- 하는 일: 마감 시각이 `cutoff`보다 이른 공고를 지우고, 지운 공고 수를 돌려준다.
- 왜: 직군·지역 테이블이 공고를 FK(외래 키)로 가리킨다. 공고를 먼저 지우면 FK 제약에 걸려 실패하므로 직군·지역을 먼저 지운다.

```java
jobPostingRepository.deleteCategoriesByDeadlineBefore(cutoff);
jobPostingRepository.deleteRegionsByDeadlineBefore(cutoff);
return jobPostingRepository.deleteAllByDeadlineBefore(cutoff);
```

### `JobPostingRepository.deleteAllByDeadlineBefore()`

- 하는 일: `deadline < cutoff`인 공고를 지운다. 마감 시각이 `cutoff`와 똑같은 공고는 남는다.
- 왜: 상시채용은 `deadline`이 NULL이다. SQL에서 NULL과 비교한 결과는 참이 아니라서 따로 조건을 쓰지 않아도 지워지지 않는다.

## 헷갈리기 쉬운 것

- `JobPosting`에 `cascade = ALL`이 있어도 벌크 DELETE에는 적용되지 않는다. cascade는 엔티티를 하나씩 `delete()`할 때만 동작한다. 그래서 직군·지역을 직접 지운다.
- `@Modifying(clearAutomatically = true)`: 벌크 DELETE는 영속성 컨텍스트(JPA가 조회한 엔티티를 담아 두는 곳)를 거치지 않는다. 지워진 엔티티가 남아 있지 않게 실행한 뒤 비운다.

## 한계·다음 이슈

- 하루 한 번 지우므로, 마감이 지난 공고가 다음 새벽 4시까지는 목록에 보일 수 있다.
- 내려간 공고(마감 전인데 출처에서 사라진 공고)는 지우지 않는다. 수집기 없이 `last_seen_at`만 보고 지우면 수집이 멈췄을 때 멀쩡한 공고까지 지울 수 있어서, 사람인 수집기 이슈에서 함께 한다.
