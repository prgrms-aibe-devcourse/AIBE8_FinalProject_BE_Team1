# #318 출처별 수집 상태 조회 API

- 이슈: #318 · 담당: 현정 · 작성일: 2026-12-23

## 한 줄 요약

관리자가 DB에 접속하지 않고 출처마다 마지막 수집이 어떻게 끝났는지 볼 수 있게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/admin/sources/collect-status` — 모든 출처의 수집 상태를 준다. |
| CollectStatusResponse | 출처 하나의 수집 상태를 담는다. |
| CollectLogMapper | 출처와 마지막 수집 기록과 마지막 성공 시각을 응답 하나로 합친다. |
| CollectLogRepository | 넘긴 상태를 뺀 마지막 기록을 찾는 메서드를 추가했다. |
| CollectLogService | `getCollectStatuses()`를 추가했다. |
| SourceAdminControllerDocs | Swagger 설명을 적었다. |

## 흐름

```text
GET /api/admin/sources/collect-status
 → ADMIN이 아니면 403, 로그인하지 않았으면 401
 → SourceAdminController.getCollectStatuses()
 → CollectLogService.getCollectStatuses()
      ① 꺼진 출처까지 모든 출처를 id 순서로 찾는다
      ② 출처마다 LOCKED를 뺀 마지막 기록을 찾는다
      ③ 출처마다 마지막 성공 기록의 시작 시각을 찾는다
      ④ 응답 하나로 합친다
 → 200
```

## 응답 읽는 법

| 상황 | 값 |
| --- | --- |
| 마지막 수집 성공 | `lastStatus`가 `SUCCESS`이고 `lastErrorMessage`가 null |
| 마지막 수집 실패 | `lastStatus`가 `FAILED`이고 `lastErrorMessage`에 실패 이유 |
| 수집 중 | `lastStatus`가 `RUNNING`이고 `lastFinishedAt`이 null |
| 수집한 적 없음 | `last`로 시작하는 값이 모두 null |
| 성공한 적 없음 | `lastSuccessStartedAt`이 null |

## 핵심 결정

### 마지막 수집을 고를 때 LOCKED 기록을 뺀다

LOCKED는 이미 수집 중이라 이번 수집을 건너뛰었다는 기록이다.
이 기록을 마지막 수집으로 보여주면 앞 수집이 실패했거나 멈췄을 때 실제 결과를 알 수 없다.

### 출처마다 마지막 수집과 마지막 성공을 따로 조회한다

출처가 15개라서 DB를 31번 조회한다.
한 번에 모아 조회하면 3번이지만 모든 기록을 읽고 정렬해야 한다.
90일치 기록 약 78,000개로 재 보니 마지막 수집을 모두 찾는 데 따로 조회하면 약 80ms(출처별 시간을 더한 추정값)이고 한 번에 조회하면 220~270ms였다.
관리자가 가끔 부르는 API이고 코드도 짧아서 따로 조회한다.

## 다른 사람이 쓰는 법

```bash
curl "localhost:8080/api/admin/sources/collect-status" \
  -H "Authorization: Bearer <관리자 accessToken>"
```

- 자세한 실패 원인은 서버 로그에 있다. `lastErrorMessage`에는 실패 종류만 담는다.

## 헷갈리기 쉬운 것

- `lastSuccessStartedAt`은 끝난 시각이 아니라 마지막으로 성공한 수집의 시작 시각이다.
- 꺼진 출처도 나온다. 끄기 전에 남은 마지막 결과가 그대로 보이므로 `enabled`를 함께 본다.

## 확인 결과

`./gradlew build`를 실행해 전체 테스트 1014개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 마지막 수집이 실패한 출처 | 테스트 | 실패 이유와 마지막 성공 시각이 함께 나옴 |
| LOCKED 기록이 가장 늦은 출처 | 테스트 · 로컬 서버 | 그 앞의 실제 수집 결과가 나옴 |
| 수집한 적 없는 출처 | 테스트 · 로컬 서버 | `last` 값이 모두 null |
| 꺼진 출처 | 테스트 · 로컬 서버 | 목록에 나옴 |
| 출처 순서 | 테스트 · 로컬 서버 | id 순서 |
| 일반 회원 | 테스트 · 로컬 서버 | 403 `FORBIDDEN_EXCEPTION` |
| 로그인하지 않음 | 테스트 · 로컬 서버 | 401 `UNAUTHORIZED_EXCEPTION` |
| 토스는 실제로 수집하고 우아한형제들은 URL을 틀리게 바꿈 | 로컬 서버 | 토스는 `SUCCESS`이고 우아한형제들은 `FAILED` |

## 한계·다음 이슈

- 수집 기록이 쌓일수록 마지막 수집을 찾는 시간이 늘어난다. 느려지면 인덱스를 추가한다.
- 수집하다가 서버가 꺼지면 RUNNING 기록이 그대로 남아 수집 중으로 보인다.
- 한 출처의 수집 기록과 건너뛴 기록을 보는 API는 다음 이슈에서 만든다.
