# #134 채용공고 폴더 목록과 파일 내용 조회 API

- 이슈: #134 · 담당: 지웅 · 작성일: 2026-12-14

## 한 줄 요약

탐색기의 채용공고 폴더 목록(직군 4개 × 신입 · 경력 파일)과, 파일을 열었을 때 보이는 공고 목록(마감일 순 200개, 지역 구역별)을 주는 API를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/job-postings/folders` — 사람인 폴더 안의 직군 폴더와 신입 · 경력 파일. `hackerNews`는 아직 null |
| API | `GET /api/public/job-postings?category=&career=` — 파일 하나의 공고를 지역 구역으로 묶어 준다 |
| 새 클래스 | `JobPostingController` · `JobPostingControllerDocs` — 두 API와 Swagger 문서 |
| 새 enum | `JobCareer` — 파일 종류(신입 · 경력). 파일마다 보여 줄 경력 조건(`levels`)을 들고 있다 |
| 새 dto | `JobFolderListResponse` · `JobSourceFolderResponse` · `JobCategoryFolderResponse` · `JobFileResponse`(폴더 목록), `JobPostingFileResponse` · `JobRegionResponse` · `JobPostingResponse`(파일 내용) |
| 바뀐 것 | `JobPostingRepository` — 공고 id 고르기 쿼리, 지역과 함께 가져오기 |
| 바뀐 것 | `ErrorCode.INVALID_JOB_FILTER` — 직군 · 경력 값이 비었거나 틀릴 때 400 |
| 옮긴 것 | `JobCategory` · `JobRegion` · `ExperienceLevel`을 `job/entity`에서 `job/enums`로 (#147 규칙) |

- 폴더 목록에는 파일별 공고 수를 주지 않는다. 탐색기는 파일 이름만 보여 주므로 DB를 조회하지 않고 enum으로 만든다.

## 흐름

```
GET /api/public/job-postings/folders → JobPostingController.getFolders()
     → JobPostingService.getFolders()
          JobCategory.values() × JobCareer.values()로 폴더 · 파일을 만든다 (DB 조회 없음)
     → 200 { saramin: { folderName: "saramin", folders: [...] }, hackerNews: null }

GET /api/public/job-postings?category=BACKEND&career=NEW → JobPostingController.getPostingFile()
     → JobPostingService.getPostingFile(category, career)
          ① 문자열을 JobCategory · JobCareer로 바꾼다 (비었거나 없는 값 → 400 INVALID_JOB_FILTER)
          ② 직군 + 경력 조건(신입 파일은 NEW · ANY)에 맞는 공고 id를
             마감일 가까운 순(상시채용은 맨 뒤)으로 200개 고른다
          ③ 고른 공고를 지역과 함께 한 번에 가져와 ②의 순서로 다시 놓는다
          ④ 지역 구역으로 묶는다. 근무지가 여러 곳이면 구역마다 넣고, 공고가 없는 지역은 뺀다
     → 200 { category, career, regions: [{ region: "서울", postings: [...] }, ...] }
```

## 핵심 메서드

### `JobPostingRepository.findIdsByCategoryAndExperienceLevels()` + `findAllWithRegionsByIdIn()`

- 하는 일: 공고 id만 정렬해 200개 고르고, 그 id의 공고를 지역과 함께 가져온다.
- 왜: 컬렉션 fetch(지역을 같이 가져오기)와 개수 제한을 한 쿼리에 쓰면 Hibernate가 DB에서 자르지 않고 전부 가져와 메모리에서 자른다. 그래서 두 번에 나눴다.

```java
order by p.deadline asc nulls last, p.id asc   // 상시채용(null)은 맨 뒤

List<Long> ids = jobPostingRepository.findIdsByCategoryAndExperienceLevels(
        category, career.getLevels(), PageRequest.of(0, MAX_POSTING_COUNT));
```

### `JobPostingService.parseFilter()`

- 하는 일: 쿼리 문자열을 enum으로 바꾸고, 못 바꾸면 `INVALID_JOB_FILTER`를 던진다.
- 왜: 파라미터를 enum으로 바로 받으면 공통 `INVALID_TYPE_EXCEPTION`이 나가서 명세의 에러 코드와 달라진다. 빠진 값도 같은 에러로 답하려고 컨트롤러는 `required = false`로 받는다.

```java
return Arrays.stream(values)
        .filter(candidate -> candidate.name().equals(value))
        .findFirst()
        .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_JOB_FILTER));
```

### `JobPostingService.groupByRegion()`

- 하는 일: 마감일 순으로 놓인 공고를 지역 구역으로 묶는다.
- 왜: `EnumMap`은 enum 선언 순서로 돌기 때문에 지역 순서가 정책 순서(서울 → 기타)와 저절로 같아진다. 구역 안에서는 공고를 넣은 순서(마감일 순)가 유지된다.

```java
posting.getRegionValues().forEach(region -> postingsByRegion
        .computeIfAbsent(region, ignored -> new ArrayList<>())
        .add(response));
```

## 헷갈리기 쉬운 것

- `nulls last`: JPQL 정렬에서 null을 맨 뒤로 보내는 문법. MySQL에는 이 문법이 없어서 Hibernate가 MySQL에서 같은 결과가 나오는 SQL로 바꿔 보낸다. 테스트(`마감일이_가까운_순이고_상시채용은_맨_뒤에_온다`)로 확인했다.
- 경력 무관(ANY) 공고는 신입 · 경력 파일에 모두 나온다. `JobCareer.levels`가 `{NEW, ANY}` · `{EXPERIENCED, ANY}`이기 때문이다. (POL-JOB-07)

## 한계·다음 이슈

- 출처(source_id)로 거르지 않는다. 사람인 출처가 아직 등록되지 않았고, HN 채용공고는 직군이 없어 직군 조인에서 빠진다. 사람인 출처가 꺼졌을 때 `saramin`을 null로 주는 것은 사람인 수집기 이슈에서 한다.
- `hackerNews` 폴더는 HN 채용공고 이슈에서 채운다.
