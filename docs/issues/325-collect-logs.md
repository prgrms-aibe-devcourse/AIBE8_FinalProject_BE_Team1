# #325 출처별 수집 기록 조회 API

- 이슈: #325 · 담당: 현정 · 작성일: 2026-12-24

## 한 줄 요약

관리자가 DB에 접속하지 않고 출처 하나의 최근 수집 기록 20건을 볼 수 있게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/admin/sources/{sourceId}/collect-logs` — 출처 하나의 최근 수집 기록을 준다. |
| CollectLogResponse | 수집 기록 하나를 담는다. |
| CollectLogMapper | 수집 기록 목록을 응답 목록으로 바꾼다. |
| CollectLogRepository | 출처의 기록을 최신순으로 정한 개수만큼 찾는 메서드를 추가했다. |
| CollectLogService | `getCollectLogs()`를 추가했다. |
| SourceAdminControllerDocs | Swagger 설명을 적었다. |

## 흐름

```text
GET /api/admin/sources/{sourceId}/collect-logs
 → ADMIN이 아니면 403, 로그인하지 않았으면 401
 → SourceAdminController.getCollectLogs()
 → CollectLogService.getCollectLogs()
      ① 출처가 없으면 404
      ② 출처의 기록을 시작 시각 최신순으로 20건까지 찾는다
      ③ 응답 목록으로 바꾼다
 → 200
```

## 응답 읽는 법

| 상황 | 값 |
| --- | --- |
| 성공 | `status`가 `SUCCESS`이고 `savedCount`에 저장한 글 수 |
| 실패 | `status`가 `FAILED`이고 `errorMessage`에 실패 이유 |
| 이미 수집 중이라 건너뜀 | `status`가 `LOCKED` |
| 수집 중 | `status`가 `RUNNING`이고 `finishedAt`이 null |
| 수집한 적 없음 | 빈 배열 |

## 핵심 결정

### 최근 20건만 준다

이 API로 알고 싶은 것은 대부분 최근에 왜 실패했는지이다.
실패가 이어지면 최근 20건에 같은 에러 메시지가 나온다.
마지막으로 성공한 시각은 #318이 기간과 관계없이 알려 준다.
20건씩 이어서 주려면 수집 기록용 커서와 틀린 커서를 막는 코드가 더 필요하다.

## 다른 사람이 쓰는 법

```bash
curl "localhost:8080/api/admin/sources/1/collect-logs" \
  -H "Authorization: Bearer <관리자 accessToken>"
```

- 출처 id는 `GET /api/admin/sources/collect-status`의 `sourceId`에서 찾는다.
- 자세한 실패 원인은 서버 로그에 있다. `errorMessage`에는 실패 종류만 담는다.

## 헷갈리기 쉬운 것

- 수집 상태 조회(#318)는 `LOCKED` 기록을 빼지만 이 API는 `LOCKED` 기록도 준다.
- `callCount`는 API 출처만 쓴다. RSS와 Atom 출처는 null이다.
- 없는 출처는 404이고 수집한 적 없는 출처는 빈 배열이다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 1028개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 토스를 실제로 수집 | 로컬 서버 | `SUCCESS`이고 저장 수 20 |
| URL을 틀리게 바꾼 출처 | 로컬 서버 | `FAILED`이고 실패 이유가 나옴 |
| 꺼진 출처 | 로컬 서버 | 기록이 나옴 |
| 기록이 20건보다 많은 출처 | 테스트 · 로컬 서버 | 최신순으로 20건만 나옴 |
| 시작 시각이 같은 기록 | 테스트 | 나중에 저장한 기록이 먼저 나옴 |
| 다른 출처의 기록 | 테스트 | 나오지 않음 |
| LOCKED 기록 | 테스트 · 로컬 서버 | 목록에 나옴 |
| 수집한 적 없는 출처 | 테스트 · 로컬 서버 | 빈 배열 |
| 없는 출처 | 테스트 · 로컬 서버 | 404 `SOURCE_NOT_FOUND_EXCEPTION` |
| 일반 회원 | 테스트 · 로컬 서버 | 403 `FORBIDDEN_EXCEPTION` |
| 로그인하지 않음 | 테스트 · 로컬 서버 | 401 `UNAUTHORIZED_EXCEPTION` |

## 한계·다음 이슈

- 20건으로 볼 수 있는 기간은 5분마다 수집하는 뉴스가 약 1시간 40분이고 1시간마다 수집하는 기술 블로그가 약 20시간이다. 부족하면 이어서 조회하게 바꾼다.
- 기록이 쌓일수록 조회 시간이 늘어난다. 한 출처에 약 26,000개를 넣고 재 보니 약 30ms였다. 느려지면 인덱스를 추가한다.
- 수집하다가 서버가 꺼지면 RUNNING 기록이 그대로 남아 수집 중으로 보인다.
