# #165 Hacker News 채용 글 저장과 수집기

- 이슈: #165 · 담당: 지웅 · 작성일: 2026-12-15

## 한 줄 요약

Hacker News 채용 글 목록(jobstories)을 받아 새 테이블 hn_job_posting에 저장하고, 목록에서 빠진 글을 지우는 수집기를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 엔티티 | `HnJobPosting` — HN 채용 글. hn_id 유니크. 원문 링크가 없으면 HN 글 주소를 링크로 쓴다 |
| 새 테이블 | `V20261215_0953__create_hn_job_posting.sql` — hn_job_posting |
| 새 클래스 | `HackerNewsJobCollector` — 출처 `HACKER_NEWS_JOB`의 수집기 (`ApiCollector` 구현) |
| 새 클래스 | `HnJobPostingService` — 저장된 번호 찾기, 새 글 저장, 목록에 없는 글 삭제 |
| 새 dto | `CollectedHnJobPosting`(수집기가 넘길 글), `HnJobPostingSaveResult`(저장 · 중복 수) |
| 바뀐 것 | `HackerNewsClient.getJobStoryIds()` — 채용 글 번호 목록(`/jobstories.json`) |
| 바뀐 것 | `SourceDomain.JOB` — 채용공고 메뉴에 보일 출처 (collect 도메인) |

- 사람인 공고 테이블(job_posting)은 경력 · 직군이 필수라 쓰지 않는다 (POL-JOB-18).
- 키워드 태그는 붙이지 않는다. 키워드는 테크 피드에서만 쓴다.

## 흐름

```
CollectScheduler(06시 · 18시) → CollectService.collect(sourceId)
     → HackerNewsJobCollector.collect(context)
          ① 한도 확인 (걸리면 (0, 0, 0)으로 끝. 아무것도 지우지 않는다)
          ② 채용 글 번호 목록을 받는다 (실패하면 HN_API_CALL_FAILED_EXCEPTION → 수집 실패, 지우지 않는다)
          ③ 이미 저장한 번호는 상세를 부르지 않고 중복으로 센다
          ④ 새 번호마다 한도 확인 → 상세 요청
               job이 아니거나 지워졌거나(deleted · dead) 제목 · 시각이 없으면 건너뛴다
               상세 요청이 실패하면 그 글만 건너뛴다
               한도에 걸리면 멈춘다
          ⑤ 받은 글을 저장한다
          ⑥ 한도에 걸리지 않았으면 번호 목록에 없는 글을 지운다 (POL-JOB-21)
     → CollectResult(저장, 중복, 건너뜀)
```

## 핵심 메서드

### `HackerNewsJobCollector.collect()`

- 하는 일: 위 흐름 전체.
- 왜: 채용 글은 올린 뒤 바뀌는 값을 저장하지 않으므로, 이미 저장한 글은 상세를 다시 부를 필요가 없다. 실제로 수집해 보니 첫 수집은 32번(목록 1 + 상세 31) 불렀고, 두 번째 수집은 번호 목록 요청 1번으로 끝났다.

```java
List<Long> listedHnIds = hackerNewsClient.getJobStoryIds(context.url());
Set<Long> savedHnIds = hnJobPostingService.findSavedHnIds(listedHnIds);
...
if (!quotaExhausted) {
    hnJobPostingService.deleteUnlistedPostings(listedHnIds);
}
```

### `HnJobPostingService.deleteUnlistedPostings()`

- 하는 일: 번호 목록에 없는 글을 벌크 DELETE로 지운다.
- 왜: 정책(POL-JOB-21)은 "하루 한 번"이지만, 하루 한 번 따로 지우려면 마지막 목록을 저장해 두어야 한다. 그래서 목록을 끝까지 받은 수집마다 지운다. 목록 요청이 실패했거나 한도에 걸린 수집에서는 지우지 않는다.
- 상세 요청이 실패해 건너뛴 글도 목록에는 있으므로 지워지지 않는다. 지우는 기준이 "저장한 글"이 아니라 "받은 번호 목록"이기 때문이다.

```java
// 받은 목록이 비었으면 지우지 않는다. 빈 not in ()을 보내면 전부 지워진다
if (listedHnIds.isEmpty()) {
    return 0;
}
return hnJobPostingRepository.deleteAllByHnIdNotIn(listedHnIds);
```

## 다른 사람이 쓰는 법

- 출처 줄은 SQL로 직접 넣는다. 서버를 켜 두면 06시 · 18시에 수집한다.

```sql
INSERT INTO source (name, url, format, domain, collect_cron, daily_limit, collector_key, enabled, created_at, updated_at)
VALUES ('Hacker News Jobs', 'https://hacker-news.firebaseio.com/v0', 'API', 'JOB',
        '0 0 6,18 * * *', 500, 'HACKER_NEWS_JOB', true, NOW(6), NOW(6));
```

- `daily_limit` 500: 첫 수집도 번호 목록 1번 + 상세 최대 200번(jobstories가 주는 최대 수)이라 하루 두 번 수집해도 넘지 않는다.
- `SourceDomain`에 `JOB`을 더했다. 사람인 출처도 이 값을 쓴다.

## 한계·다음 이슈

- 조회 API(`GET /api/public/job-postings/hacker-news`)와 폴더 목록의 `hackerNews` 채우기는 다음 이슈에서 한다. HN 파일 이름은 프론트와 정한다.
- 노션 채용공고 정책 POL-JOB-21의 "하루 한 번"을 "번호 목록을 끝까지 받은 수집마다"로 고쳐야 한다.
- 건너뛸 글을 거르는 조건(`isCollectable`)과 시각 변환이 `HackerNewsCollector`와 거의 같다. 다른 점은 type(story · job)뿐이다. 세 번째 HN 수집기가 생기면 techfeed 쪽에 공통 메서드로 빼는 것을 검토한다.
