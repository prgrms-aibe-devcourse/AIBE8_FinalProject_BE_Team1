# #188 Hacker News 채용 글 저장 · 수집 코드 삭제

- 이슈: #188 · 담당: 지웅 · 작성일: 2026-12-16

## 한 줄 요약

Hacker News 채용 글을 채용공고 메뉴에서 빼기로 해서, #165에서 만든 저장 · 수집 코드와 `hn_job_posting` 테이블을 지웠다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 삭제 | `HackerNewsJobCollector`, `HnJobPostingService`, `HnJobPostingRepository`, `HnJobPosting`, `CollectedHnJobPosting`, `HnJobPostingSaveResult`, 테스트 2개 |
| 삭제 | `HackerNewsClient.getJobStoryIds()` |
| 새 SQL | `V20261216_1541__drop_hn_job_posting.sql` — `hn_job_posting` 테이블 삭제 |
| 바뀐 API | `GET /api/public/job-postings/folders` — 응답에서 `hackerNews` 필드(늘 null이었다)를 뺐다. 이제 `saramin`만 준다 |

- 왜 뺐나: HN 채용 글에는 직군 · 경력 · 지역 · 회사명 칸이 없다. 사람인 공고처럼 직군 폴더 › 경력 파일 › 지역 구역으로 나눌 수 없고, 회사명도 제목에서 추측해 꺼내야 한다. (#181에서 논의)
- 남겨 둔 것: `SourceDomain.JOB`(사람인 출처도 쓴다), 폴더 응답의 `saramin` 단계(다른 채용 출처가 생기면 같은 자리에 붙인다).

## 흐름

```
서버 시작 → Flyway가 V20261216_1541을 실행한다 → hn_job_posting 삭제

GET /api/public/job-postings/folders → JobPostingService.getFolders()
     → 200 + { saramin: { folderName: "saramin", folders: [...] } }
```

## 다른 사람이 쓰는 법

- 서버 DB에 `HACKER_NEWS_JOB` 출처 줄을 넣었다면 지운다. 수집기가 없어져서 스케줄러가 그 출처를 부를 때마다 실패를 남긴다.
  ```sql
  DELETE FROM source WHERE collector_key = 'HACKER_NEWS_JOB';
  ```
- 프론트: 폴더 목록 응답에 `hackerNews` 필드가 더 이상 없다.

## 헷갈리기 쉬운 것

- dev에 병합된 Flyway SQL(`V20261215_0953__create_hn_job_posting.sql`)은 지우거나 고치지 않는다. 이미 실행한 DB의 기록(체크섬)과 달라져 서버가 뜨지 않는다. 그래서 테이블을 지우는 SQL을 새로 추가했다.

## 한계·다음 이슈

- 노션 채용공고 정책 POL-JOB-18~21과 API 명세서의 HN 채용 글 줄은 따로 정리한다.
