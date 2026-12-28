# #391 회사 채용 페이지(Greenhouse) 공고 수집과 직무 10개 구조

- 이슈: #391 · 담당: 지웅 · 작성일: 2026-12-28

## 한 줄 요약

당근·쿠팡·크래프톤 같은 회사의 채용 페이지에서 한국 공고를 모아, 직무 파일 10개로 나눠 보여 준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/job-postings/folders` — `dev`(개발)·`etc`(그 외) 폴더와 직무 파일 10개. 폴더와 파일 이름은 영어다 |
| API | `GET /api/public/job-postings?category=BACKEND` — 직무 파일 내용. `career`는 없앴다 |
| API | `GET /api/public/job-postings/stacks` — 기술스택 필터에 보여 줄 이름 목록 |
| 새 클래스 | `GreenhouseJobCollector` — 회사마다 공고를 받아 저장하고 내려간 공고를 지운다 (수집기 키 `GREENHOUSE`) |
| 새 클래스 | `JobCategoryClassifier` — 제목과 부서로 직무를 고른다 |
| 새 클래스 | `JobStack` — 본문에서 찾을 기술스택 이름과 규칙 |
| 테이블 | `job_posting_stack` 추가 |
| 바뀐 것 | `JobCategory`를 직무 10개로 바꾸고 `JobCareer`를 없앴다 |

## 흐름

```
CollectService → GreenhouseJobCollector.collect()
     → 설정(teum.job.greenhouse.companies)의 회사마다
          ① QuotaGuard로 한도 확인 (걸리면 그 회사는 "받지 못한 회사"로 적는다)
          ② GreenhouseClient.getJobs() (실패하거나 0개면 "받지 못한 회사"로 적는다)
          ③ 한국 공고만 남기고 직무·지역·기술스택을 정리 (직무를 모르면 저장하지 않는다)
     → 모든 회사가 실패했으면 GREENHOUSE_API_CALL_FAILED_EXCEPTION (수집 실패로 기록)
     → JobPostingService.createOrUpdatePostings()
     → JobPostingService.deleteMissingPostings() (받지 못한 회사의 공고는 남긴다)

GET /api/public/job-postings?category=BACKEND
     → 직무가 없거나 틀리면 400 INVALID_JOB_FILTER
     → 공고 최대 200개를 지역 구역으로 묶어 응답
```

## 핵심 메서드

### `JobCategoryClassifier.classify()`

- 하는 일: 제목의 직무 부분 → 팀 이름까지 넣은 제목 → 부서 순으로 규칙을 대 보고, 처음 맞은 직무를 준다.
- 왜: 팀 이름을 먼저 보면 `[AI Frontier Div.] Senior Product Designer`가 디자인이 아니라 데이터·AI로 들어간다.

```java
return findByRules(roleName)
        .or(() -> findByRules(fullTitle))
        .or(() -> findGeneralDeveloper(fullTitle))
        .or(() -> findByRules(String.join(" ", departments)));
```

### `JobPostingService.deleteMissingPostings()`

- 하는 일: 이번 목록에 없는 공고를 지운다.
- 왜: 확인한 회사들의 공고에 마감일이 없어, 목록에서 사라진 것으로만 내려간 공고를 알 수 있다. 요청이 실패한 회사까지 비교하면 그 회사 공고가 모두 지워지므로 뺀다.

## 다른 사람이 쓰는 법

**프론트 (영서님)**

| 바뀐 것 | 화면에서 할 일 |
| --- | --- |
| 직군 4개 × 신입·경력 → 직무 10개 | `jobs/dev/`, `jobs/etc/` 아래에 직무마다 파일 하나를 둔다. 요청에서 `career`를 뺀다 |
| `JobCategory` 값 | `BACKEND` `FRONTEND` `MOBILE` `DATA_AI` `INFRA_SECURITY` `PRODUCT` `DESIGN` `MARKETING` `SALES` `MANAGEMENT` |
| `deadline` | `null`이면 "상시채용"으로 보여 준다. 지금 공고는 모두 `null`이다 |
| `stacks` | 공고마다 이름 목록을 준다. 그 외 직무는 항상 `[]`이고, 개발 직무도 `[]`일 수 있다. 기술스택 필터를 고르지 않았을 때는 모두 보여 준다 |
| 지역·기술스택 필터 | 서버는 거르지 않는다. 지금처럼 화면에서 거른다 |

**회사를 더할 때:** `application.yml`의 `teum.job.greenhouse.companies`에 `보드 이름: 화면에 보여 줄 이름` 한 줄을 쓴다. 한 줄을 지우면 다음 수집 때 그 회사 공고도 지워진다.

**수집을 켤 때:** 관리자 출처 API로 출처를 등록한다. 주소는 `https://boards-api.greenhouse.io/v1/boards`, 수집기 키는 `GREENHOUSE`다.

## 한계·다음 이슈

- 직무는 제목으로 추정하므로 틀릴 수 있다. 새 회사를 더하면 분류 결과를 확인해야 한다.
- 신입·경력 값은 회사마다 있거나 없어서 쓰지 않는다. `experience_level`은 모두 `ANY`다.
- 네이버·카카오·토스처럼 다른 채용 시스템을 쓰는 회사는 나오지 않는다.
