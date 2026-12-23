# #310 출처 사용 여부 변경 API

- 이슈: #310 · 담당: 현정 · 작성일: 2026-12-23

## 한 줄 요약

관리자가 다시 배포하지 않고 출처를 켜고 끌 수 있게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `PATCH /api/admin/sources/{sourceId}/enabled` — 출처를 켜거나 끈다. |
| SourceEnabledChangeRequest | 요청 값 `enabled`를 받는다. |
| Source | `changeEnabled()`를 추가했다. |
| SourceService | `changeEnabled()`를 추가했다. |
| SourceAdminControllerDocs | Swagger 설명을 적었다. |

## 흐름

```text
PATCH /api/admin/sources/{sourceId}/enabled  { "enabled": false }
 → ADMIN이 아니면 403, 로그인하지 않았으면 401
 → enabled가 없으면 400 INVALID_INPUT_EXCEPTION
 → SourceAdminController.changeEnabled()
 → SourceService.changeEnabled()
      ① 출처를 찾는다 (없으면 404 SOURCE_NOT_FOUND_EXCEPTION)
      ② 사용 여부를 바꾼다
 → 204
```

## 출처를 끄면 바뀌는 것

| 대상 | 결과 |
| --- | --- |
| 수집 | 다음 수집부터 하지 않는다. 이미 시작한 수집은 끝까지 한다. |
| 기술 블로그 회사 목록 | 그 회사가 빠진다. |
| 기술 블로그 글 조회 | 404 `TECH_BLOG_NOT_FOUND_EXCEPTION`을 준다. |
| 저장한 글 | 지우지 않는다. 다시 켜면 그대로 보인다. |

회사 목록과 글 조회는 원래 켜진 출처만 찾아서 이번에 고치지 않았다.

## 핵심 결정

### 바꿀 값을 요청에 담는다

부를 때마다 반대로 바뀌는 방식은 같은 요청을 두 번 보내면 원래대로 돌아간다.
원하는 값을 직접 보내면 지금 상태를 몰라도 원하는 결과가 나온다.

### 이미 같은 상태여도 204를 준다

409를 주면 출처가 원하는 대로 꺼져 있는데도 다시 보낸 요청이 실패한 것처럼 보인다.
204를 주면 다시 보내도 안전하고 지금 상태를 비교하는 코드도 필요 없다.

### 요청 DTO는 record로 만든다

`CONVENTION.md`에는 요청 DTO를 일반 클래스로 만든다고 적혀 있다.
`enabled`는 `true`나 `false`라서 setter로 다듬을 일이 없으므로 record로 만들었다.

### enabled를 Boolean으로 받는다

`boolean`은 값이 없을 때를 구분하지 못한다.
`Boolean`은 값이 없으면 `null`이라서 `@NotNull`이 400으로 막는다.

## 다른 사람이 쓰는 법

```bash
curl -X PATCH "localhost:8080/api/admin/sources/<출처 id>/enabled" \
  -H "Authorization: Bearer <관리자 accessToken>" \
  -H "Content-Type: application/json" \
  -d '{"enabled": false}'
```

- 출처 id는 DB마다 다를 수 있다. 끄기 전에 이름으로 확인한다.

## 헷갈리기 쉬운 것

- `SourceService.changeEnabled()`에는 `save()`가 없다. `@Transactional` 안에서 찾은 엔티티의 값이 바뀌면 JPA가 트랜잭션이 끝날 때 UPDATE를 보낸다. (변경 감지)

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 992개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 기술 블로그 출처 끄기 | 테스트 | 회사 목록에서 빠지고 글 조회는 404 |
| 다시 켜기 | 테스트 | 회사 목록과 글 조회에 다시 나옴 |
| 이미 꺼진 출처 끄기 | 테스트 | 204이고 꺼진 상태 그대로임 |
| 없는 출처 | 테스트 | 404 `SOURCE_NOT_FOUND_EXCEPTION` |
| `enabled`가 없음 | 테스트 | 400 `INVALID_INPUT_EXCEPTION` |
| 일반 회원 | 테스트 | 403 `FORBIDDEN_EXCEPTION` |
| 우아한형제들 끄기 | 로컬 서버 | 회사 9곳이 8곳이 되고 글 조회는 404 |
| 끈 뒤 다음 수집 시각 | 로컬 서버 | 토스만 수집하고 우아한형제들은 수집 기록이 늘지 않음 |
| 우아한형제들 다시 켜기 | 로컬 서버 | 회사 9곳과 글 10개가 다시 나옴 |

## 한계·다음 이슈

- 뉴스와 테크 피드는 출처를 꺼도 이미 저장한 글이 목록에 남을 수 있다.
- 이미 열어 둔 화면에서는 새로고침해야 회사 파일이 사라진다.
- 출처 목록과 수집 상태를 보는 API는 다음 이슈에서 만든다.
