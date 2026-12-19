# #236 기술 블로그 회사 파일 목록 API

- 이슈: #236 · 담당: 현정 · 작성일: 2026-12-19

## 한 줄 요약

`GET /api/public/tech-blogs`로 기술 블로그 폴더에 보일 회사 목록을 준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/tech-blogs` |
| TechBlogService | `getCompanies()`로 켜진 기술 블로그 출처를 회사 목록으로 바꾼다. |
| TechBlogMapper | `id`를 `sourceId`로 · `slug`를 `fileName`으로 바꾼다. |
| TechBlogCompanyResponse | `sourceId · name · fileName` |
| SourceService | `findEnabledSources()`로 켜진 출처를 종류별로 id 순서로 찾는다. |
| SourceMapper | `toInfoList()`를 더했다. |
| SourceInfo | `slug`를 더했다. |
| 테스트 | `TechBlogControllerTest`에 1개를 더했다. |

## 흐름

```text
GET /api/public/tech-blogs
  → TechBlogController.getCompanies()
  → TechBlogService.getCompanies()
       ① SourceService.findEnabledSources(TECH_BLOG)
          → SourceRepository.findAllByDomainAndEnabledTrueOrderByIdAsc()
          → SourceMapper.toInfoList()
       ② TechBlogMapper.toCompanyResponses()
  → List<TechBlogCompanyResponse> (켜진 출처가 없으면 빈 배열)
```

## 핵심 결정

### 회사 순서는 출처 id 오름차순이다

이슈 본문에는 순서가 없다.
순서를 정하지 않으면 DB가 주는 대로 나와서 화면 순서가 바뀔 수 있다.
id 순서면 Flyway로 넣은 순서(토스 → 카카오 → … → 인프랩)가 나오고 새로 등록한 회사는 맨 뒤에 붙는다.

### 목록 조회도 collect의 공통 메서드로 둔다

`findEnabledSources(domain)`는 #237 `findEnabledSource(sourceId, domain)`의 목록 버전이다.
출처 종류를 인자로 받으므로 다른 도메인도 다시 쓸 수 있다.

### fileName은 slug를 확장자 없이 준다

뉴스 카테고리 목록(#183)과 같은 규칙이다.
확장자와 대소문자는 프런트 폴더 구조 테마가 정한다.

## 다른 사람이 쓰는 법

- 프런트는 이 목록의 `sourceId`로 회사 글 목록 `GET /api/public/tech-blogs/{sourceId}/articles`(#237)를 부른다.
- 출처를 끄면 그 회사가 목록에서 빠진다.

## 헷갈리기 쉬운 것

- MapStruct는 `toCompanyResponses(List<SourceInfo>)`를 만들 때 같은 매퍼의 `toCompanyResponse(SourceInfo)`를 원소마다 부른다. 그래서 `@Mapping`은 하나짜리 메서드에만 붙인다.

## 한계·다음 이슈

- 회사 목록 캐시는 없다. 캐시는 나중에 성능 개선으로 한다.
- 켜진 기술 블로그에 slug가 없으면 `fileName`이 null로 나간다. 등록 API(#235)가 기술 블로그 slug를 꼭 받으므로 DB를 직접 고치지 않으면 생기지 않는다.

## 확인 결과

`./gradlew build`를 실행해 전체 테스트 683개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 켜진 기술 블로그만 · id 순서 · fileName | 테스트 | 첫 항목 `토스` · `toss` · 꺼진 기술 블로그와 뉴스 출처는 빠짐 |
| 로컬 DB 9곳 | `bootRun` 뒤 curl로 호출 | 200 · 913 토스 `toss`부터 921 인프랩 `inflab`까지 9개 |
