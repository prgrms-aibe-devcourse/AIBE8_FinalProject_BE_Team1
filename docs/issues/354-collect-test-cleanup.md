# #354 공통 수집 테스트에서 겹치는 테스트 정리

- 이슈: #354 · 담당: 현정 · 작성일: 2026-12-24

## 한 줄 요약

공통 수집에서 겹치는 테스트 11개를 지우고 입력값만 다른 테스트를 합쳤다.

## 지운 테스트

| 클래스 | 지운 테스트 | 지운 이유 |
| --- | --- | --- |
| ArticleContentQueryTest | DB 조회 오류를 그대로 전달 | 가짜 객체가 던진 예외만 확인했다. |
| SourceServiceTest | 켜진 출처를 id로 찾기 | 꺼진 출처로 찾는 테스트가 같은 조회를 확인한다. |
| SourceServiceTest | 켜진 출처를 이름으로 찾기 | 꺼진 출처로 찾는 테스트가 같은 조회를 확인한다. |
| SourceServiceTest | GeekNews 출처 찾기 | GeekNewsServiceTest가 같은 이름으로 출처를 찾는다. |
| SourceServiceTest | 없는 출처의 사용 여부 변경 | SourceAdminControllerTest가 404로 확인한다. |
| SourceAdminControllerTest | 요약 길이가 음수면 400 | 경계값인 0 테스트가 같은 규칙을 확인한다. |
| ArticleServiceTest | 모든 ID가 없으면 빈 목록 | 없는 ID를 빼는 테스트가 확인한다. |
| ArticleServiceTest | 같은 링크가 있으면 true | 다른 출처의 같은 링크 테스트가 확인한다. |
| CollectSchedulerTest | 수집 시각인 출처가 없는 경우 | 시각이 된 출처만 수집하는 테스트가 확인한다. |
| SummaryCleanerTest | 요약이 null이면 본문으로 요약 | 요약이 말줄임표뿐인 테스트가 본문으로 넘어가는 동작을 확인한다. |
| CollectLogServiceTest | 없는 수집기 키이면 빈 값 | 성공 기록이 없는 테스트가 조회 결과가 없는 경우를 확인한다. |

## 합친 테스트

| 클래스 | 합친 내용 |
| --- | --- |
| SourceAdminControllerTest | 출처 형식에 맞지 않는 칸 5개 |
| SourceAdminControllerTest | 수집 상태와 기록 조회의 403 2개 |
| SourceAdminControllerTest | 수집 상태와 기록 조회의 401 2개 |
| SourceServiceTest | 이름이 null인 경우와 공백인 경우 |
| ArticleServiceInputTest | size가 1보다 작은 경우와 100보다 큰 경우 |
| ValidCronValidatorTest | 자리 수가 틀린 경우와 범위를 넘은 경우와 매크로인 경우 |

확인하는 입력값은 줄이지 않았다.

`ArticleService` 단위 테스트 파일 5개는 `ArticleServiceInputTest` 하나로 모았다.

## 남긴 테스트

### `출처를_끄고_다시_켜면_DB의_사용_여부가_바뀐다`

- 처음에는 컨트롤러 테스트와 겹친다고 보고 지우려고 했다.
- 컨트롤러 테스트는 `@Transactional` 안에서 돌아서 DB에 커밋된 값을 확인하지 못한다.
- `changeEnabled()`에서 `@Transactional`을 빼 보니 이 테스트만 실패했다.

### 출처 등록과 사용 여부 변경의 403

- 두 API는 HTTP 메서드와 본문이 달라서 합치지 않았다.
- 사용 여부 변경 테스트는 값이 그대로인지도 확인한다.

## 확인 결과

- 포맷 검사와 전체 테스트가 통과했다.
- 운영 코드는 바꾸지 않았다.
