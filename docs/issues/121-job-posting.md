# #121 채용공고 저장과 같은 공고 갱신

- 이슈: #121 · 담당: 지웅 · 작성일: 2026-12-10

## 한 줄 요약

수집기가 넘긴 채용공고 목록을 job_posting · job_posting_category · job_posting_region에 저장하고, 같은 출처의 같은 공고 번호는 바뀐 값만 갱신한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 엔티티 | `JobPosting` — 공고. (source_id, external_id) 유니크. 직군 · 지역을 `@OneToMany`로 들고 있다 |
| 새 엔티티 | `JobPostingCategory` · `JobPostingRegion` — 공고 하나에 직군 · 지역 여러 개. (job_posting_id, 값) 유니크 |
| 새 enum | `JobCategory`(BACKEND · FRONTEND · CLOUD · DEVOPS), `ExperienceLevel`(NEW · EXPERIENCED · ANY), `JobRegion`(SEOUL ~ ETC) |
| 새 클래스 | `JobPostingService.createOrUpdatePostings()` — 공고 목록 저장 · 갱신, 건수 반환 |
| 새 dto | `CollectedJobPosting`(수집기가 넘길 공고), `JobPostingSaveResult`(저장 · 갱신 · 중복 건수) |

- 칼럼은 팀 ERD SQL을 따랐다. ERD에 없던 유니크 제약 세 개만 더했다 (POL-JOB-13을 DB에서도 막기 위해).

## 흐름

```
수집기(다음 이슈) → JobPostingService.createOrUpdatePostings(sourceId, postings)
     ① 빈 목록이면 (0, 0, 0)을 바로 돌려준다
     ② 한 목록 안의 같은 공고 번호는 첫 번째만 남긴다
     ③ 이미 저장된 공고를 직군 · 지역과 함께 쿼리 한 번으로 가져온다
     ④ 이미 있는 공고: last_seen_at을 이번 시각으로 바꾼다
          내용이 다르면 바꾸고 갱신으로 센다, 같으면 중복으로 센다
     ⑤ 새 공고: 직군 · 지역과 함께 저장한다 (cascade)
     → JobPostingSaveResult(저장, 갱신, 중복). 세 수를 더하면 받은 공고 수
```

## 핵심 메서드

### `JobPostingService.createOrUpdatePostings()`

- 하는 일: 위 흐름 전체. 같은 출처 + 같은 공고 번호면 새로 저장하지 않는다. (POL-JOB-13)
- 왜: 공고는 마감일이 연장되는 등 값이 바뀌어서 공통 중복 방지(같으면 건너뛰기)를 쓸 수 없다. 공고마다 조회하지 않으려고 IN 조회 한 번으로 기존 공고를 가져온다.

```java
existing.markSeen(seenAt);
if (!existing.hasSameContent(posting)) {
    existing.updateContent(posting);
    updatedCount++;
}
```

### `JobPosting.replaceCategories()` · `replaceRegions()`

- 하는 일: 직군 · 지역 목록을 새 목록으로 바꾼다. 빠진 것만 지우고 새것만 더한다.
- 왜: 전부 지우고 다시 넣으면 Hibernate가 INSERT를 DELETE보다 먼저 보내서, 남아 있는 값(예: BACKEND)이 `Duplicate entry` 유니크 제약에 걸린다. 테스트로 확인했다.

```java
categories.removeIf(category -> !newCategories.contains(category.getCategory()));
Set<JobCategory> kept = getCategoryValues();
newCategories.stream()
        .filter(category -> !kept.contains(category))
        .forEach(category -> categories.add(new JobPostingCategory(this, category)));
```

## 다른 사람이 쓰는 법

- 채용공고 수집기는 출처 응답을 `CollectedJobPosting`으로 바꿔 `createOrUpdatePostings(sourceId, postings)`에 넘긴다. 마감일이 없으면 `deadline`에 null을 넣는다(상시채용).
- 결과의 `savedCount`는 collect_log의 saved_count에, `updatedCount + duplicateCount`는 duplicate_count에 쓴다. 갱신한 공고도 새로 저장한 것은 아니기 때문이다.

## 헷갈리기 쉬운 것

- `@OneToMany(mappedBy = "jobPosting", cascade = ALL, orphanRemoval = true)`: 공고를 저장 · 삭제하면 직군 · 지역도 같이 저장 · 삭제된다. 목록에서 빠진 직군은 DB에서도 지워진다(orphanRemoval). 공고를 지우면 직군 · 지역도 지워진다는 정책(POL-JOB-14)을 엔티티에 담았다.
- `@EntityGraph(attributePaths = {"categories", "regions"})`: 공고를 조회할 때 직군 · 지역을 같이 가져온다. 없으면 공고마다 직군 · 지역 조회가 따로 나간다(N+1). 두 컬렉션을 같이 가져오려면 `List`가 아니라 `Set`이어야 한다.

## 한계·다음 이슈

- 사람인 API 호출과 수집기(`ApiCollector`)는 API 키 승인 뒤 다음 이슈에서 붙인다. 직군 · 경력 · 지역 판단도 그때 한다.
- 조회 API 2개(폴더 목록, 직군 · 경력별 공고)와 마감 · 내려간 공고 정리는 다음 이슈에서 한다. 내려간 공고 판단에 `last_seen_at`을 쓸 수 있다.
- HN 채용공고(POL-JOB-18~21)는 정책이 확정되면 따로 한다.
