# #362 서버가 꺼져 RUNNING으로 남은 수집 기록 정리

- 이슈: #362 · 담당: 현정 · 작성일: 2026-12-24

## 한 줄 요약

수집 중에 서버가 꺼져 `RUNNING`으로 남은 수집 기록을 서버를 켤 때 `FAILED`로 바꾸게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| CollectScheduler | 서버를 켤 때 남은 기록을 정리하는 `failInterruptedCollects()`를 추가했다. |
| CollectLogRepository | 상태로 수집 기록을 찾는 메서드를 추가했다. |
| ErrorCode | `COLLECT_INTERRUPTED_EXCEPTION`을 추가했다. |

## 흐름

```text
서버 시작
 → CollectScheduler.failInterruptedCollects()
      ① RUNNING 기록을 모두 찾는다
      ② FAILED로 바꾸고 에러 메시지와 종료 시각을 넣는다
 → 매분 예약 수집 시작
 → 서버 준비가 끝나면 놓친 수집 실행
```

## 핵심 결정

### 서버를 켤 때 정리한다

배포할 때 `docker rm -f`가 서버를 강제로 종료한다.
그래서 서버가 꺼지기 직전에는 정리할 수 없다.
서버는 한 대이고 이전 서버를 끈 뒤에 새 서버를 켠다.
새 서버가 켜질 때 남아 있는 `RUNNING`은 모두 이전 서버의 기록이다.

### `@PostConstruct`에서 실행한다

`@Scheduled` 예약은 `ApplicationReadyEvent`보다 먼저 시작된다.
이 이벤트에서 정리하면 방금 시작한 수집을 실패로 바꿀 수 있다.
`@PostConstruct`는 예약이 시작되기 전에 실행된다.

### 새 상태를 만들지 않고 `FAILED`를 쓴다

중단된 수집을 따로 처리하는 코드가 없다.
중단된 것은 에러 메시지로 구분한다.

## 헷갈리기 쉬운 것

- `@PostConstruct`는 객체를 만들고 필요한 값을 넣은 직후에 한 번 실행할 메서드를 표시한다.
- `finishedAt`은 서버가 꺼진 시각이 아니라 정리한 시각이다.
- `savedCount`는 0으로 남는다. 서버가 꺼지기 전에 저장한 글은 이 숫자에 들어가지 않는다.
- `teum.collect.scheduler-enabled`가 `false`이면 정리도 실행하지 않는다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 수집 중에 서버를 강제 종료 | 로컬 서버 `kill -9` | `RUNNING`으로 남음 |
| 서버를 다시 켬 | 테스트 · 로컬 서버 | `FAILED`이고 에러 메시지와 종료 시각이 들어감 |
| `SUCCESS`와 `LOCKED` 기록 | 로컬 서버 | 바뀌지 않음 |

## 한계·다음 이슈

- 서버를 두 대 이상으로 늘리면 다른 서버가 수집 중인 기록도 `FAILED`로 바꾼다. 서버를 늘릴 때 다시 정한다.
- 로컬에서 서버 두 개를 같은 DB에 연결해도 같은 일이 생긴다.
- 중단된 수집은 바로 다시 실행하지 않는다. 다음 예약 시각에 수집한다.
