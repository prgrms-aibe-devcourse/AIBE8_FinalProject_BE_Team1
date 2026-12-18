# #111 출처별 수집 주기에 맞춰 자동 수집하는 스케줄러

- 이슈: #111 · 담당: 현정 · 작성일: 2026-12-11

## 한 줄 요약

CollectScheduler가 1분마다 collect_cron 시각이 된 출처를 SCHEDULED로 수집하고 서버가 켜질 때 놓친 수집을 한 번 채우고 같은 출처가 이미 수집 중이면 LOCKED로 남긴다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 것 | `CollectScheduler` · 1분 확인 · 켜질 때 놓친 수집 채우기 · 수집 풀 4개 |
| 바뀐 것 | `CollectService` · 출처 id별 서버 메모리 잠금 |
| 바뀐 것 | `CollectStatus` · `LOCKED` 추가 |
| 바뀐 것 | `CollectLog` · `locked()` 추가 |
| 바뀐 것 | `ErrorCode` · `COLLECT_LOCKED_EXCEPTION` 추가 |
| 바뀐 것 | `SourceRepository` · `findAllByEnabledTrue()` 추가 |
| 바뀐 것 | `CollectLogRepository` · `findFirstBySourceIdOrderByStartedAtDesc()` 추가 |
| 설정 | `build.gradle` · 테스트 중에는 스케줄러를 끔 |
| 테스트 | `CollectSchedulerTest` 6개 · `CollectServiceTest` 2개 추가 |

## 흐름

```
서버가 다 켜짐 (ApplicationReadyEvent)
  collectMissedSources()
    켜진 출처마다 마지막 collect_log의 started_at을 읽음
      기록 없음 → 건너뜀
      started_at 다음 cron 시각이 지금보다 앞 → 풀에 넘김 (한 번만)

매분 0초 (@Scheduled "0 * * * * *")
  collectDueSources()
    지금 한국 시각을 분 단위로 자름
    켜진 출처마다 이번 1분 안에 cron 시각이 있으면 → 풀에 넘김

풀 스레드 (collect-0 ~ collect-3)
  CollectService.collect(sourceId, SCHEDULED)
    ① 없는 출처 · 꺼진 출처면 예외 (기록 없음)
    ② 같은 출처가 수집 중이면 LOCKED 저장하고 끝
    ③ RUNNING 저장 → 수집 → SUCCESS나 FAILED
    ④ finally: 잠금 풀기
  밖으로 나온 예외는 "예약 수집 실패" 로그만 남김
```

## 핵심 메서드

### `CollectService.collect()` 잠금

- 하는 일: 같은 출처가 수집 중이면 수집하지 않고 LOCKED 기록을 남긴다.
- `ConcurrentHashMap.newKeySet()`의 `add()`는 확인과 넣기를 한 번에 해서 두 스레드가 동시에 넣어도 하나만 true를 받는다.
- 출처 id마다 따로 막아서 다른 출처끼리는 서로 기다리지 않는다.

```java
if (!runningSourceIds.add(sourceId))
    return collectLogRepository.save(CollectLog.locked(...));
try {
    return run(source, triggerType);
} finally {
    runningSourceIds.remove(sourceId);
}
```

### `CollectScheduler.isDue()`

- 하는 일: 이번 1분 안에 cron 시각이 있는지 본다.
- `next()`는 넘긴 시각보다 뒤의 시각을 주므로 분 시작에서 1나노초를 빼서 넘긴다. 그래야 06:00:00 정각도 잡힌다.

```java
LocalDateTime next = CronExpression.parse(source.getCollectCron()).next(minute.minusNanos(1));
return next != null && next.isBefore(minute.plusMinutes(1));
```

### `CollectScheduler.isMissed()`

- 하는 일: 마지막 수집 뒤에 지나간 cron 시각이 있는지 본다.
- 여러 번 놓쳤어도 한 번만 수집한다.
- 기록이 없는 출처는 수집하지 않고 다음 cron 시각을 기다린다.

```java
return collectLogRepository
        .findFirstBySourceIdOrderByStartedAtDesc(source.getId())
        .map(last -> {
            LocalDateTime next = CronExpression.parse(source.getCollectCron()).next(last.getStartedAt());
            return next != null && next.isBefore(now);
        })
        .orElse(false);
```

## 다른 사람이 쓰는 법

- 출처를 자동 수집하려면 `source.enabled`를 true로 두고 `source.collect_cron`에 Spring cron 6칸(초 분 시 일 월 요일)을 넣는다.
  - 예: 5분마다 `0 */5 * * * *` · 06시와 18시 `0 0 6,18 * * *`
  - cron은 Asia/Seoul로 읽는다.
- 리눅스 crontab처럼 5칸으로 넣으면 안 된다. 지금은 넣을 때 검사하지 않는다.
- 수집기는 바꿀 것이 없다. 스케줄러는 `CollectService.collect()`만 부른다.
- 다음 이슈의 수동 수집 API도 `CollectService.collect()`를 부르면 같은 잠금을 쓴다.
  - LOCKED가 돌아오면 409 응답에 `COLLECT_LOCKED_EXCEPTION`을 쓸 수 있다.

## 헷갈리기 쉬운 것

**LOCKED와 skipped_count**
- LOCKED는 실행 하나가 통째로 건너뛰어졌다는 상태다.
- skipped_count는 수집은 했는데 버린 글 수다.
- LOCKED 기록은 started_at과 finished_at이 같고 저장 수는 0이고 call_count는 NULL이다.

**테스트에서 스케줄러가 꺼지는 이유**
- `build.gradle`이 테스트 JVM에 `readme.collect.scheduler-enabled=false`를 넣는다.
- `CollectScheduler`의 `@ConditionalOnProperty`가 이 값이 false면 빈을 만들지 않는다.
- 값이 없으면 빈을 만든다. 로컬 실행과 배포 서버는 값을 넣지 않으니 켜진다.
- **IntelliJ 자체 실행기로 테스트를 돌리면 `build.gradle` 설정이 적용되지 않는다.** 이때는 테스트 중에도 스케줄러가 매분 실제 출처를 수집할 수 있다. Settings → Build Tools → Gradle → Run tests using을 Gradle로 둔다.

**`@Async` 대신 스케줄러 안에 풀을 둔 이유**
- 풀을 Executor 빈으로 등록하면 Spring Boot 기본 `applicationTaskExecutor`가 사라진다.
- 나중에 채팅 알림 같은 `@Async` 작업이 기본 풀을 쓸 수 있게 수집 풀은 `CollectScheduler` 필드로 둔다.

## 확인 결과

- `./gradlew spotlessCheck test`가 통과했다. (테스트 260개)
- `CollectSchedulerTest`
  - 06:00에는 NewsData · RSS 뉴스 · HN 글 셋 다 SCHEDULED로 수집한다.
  - 06:05에는 RSS 뉴스만 수집한다.
  - 06:01에는 아무 출처도 수집하지 않는다.
  - 06:20에 켜지면 마지막 수집 뒤 시각이 지난 NewsData와 HN 글만 한 번씩 수집한다.
  - 다음 수집 시각이 06:20인 RSS 뉴스와 기록이 없는 출처는 켜질 때 수집하지 않는다.
- `CollectServiceTest`
  - 같은 출처를 동시에 두 번 수집하면 하나는 LOCKED로 남는다.
  - 수집이 실패해도 잠금이 풀려서 같은 출처를 다시 수집할 수 있다.

## 한계·다음 이슈

- 잠금은 서버 메모리라서 서버가 한 대일 때만 맞다.
  - 서버를 늘리면 스케줄러를 한 서버에서만 켜고(`README_COLLECT_SCHEDULER_ENABLED=false`) 잠금을 Redis로 바꿀지 그때 정한다.
- cron 문자열에 오타가 있으면 `CronExpression.parse()` 예외로 그 뒤 출처까지 그 분에 판정되지 않는다.
  - 출처 등록 API에서 `CronExpression.isValidExpression()`으로 막는다.
  - Flyway 초기 데이터와 DB 직접 수정은 6칸 형식인지 직접 확인한다.
- 서버가 꺼질 때 수집 중이던 collect_log는 RUNNING으로 남는다. 다음 이슈에서 처리한다.
- 켜질 때 채우기와 1분 확인이 같은 출처를 함께 넘기면 하나는 LOCKED가 되거나 한 번 더 수집한다. 이미 저장한 글은 guid로 걸러진다.
- 관리자 수동 수집 API는 다음 이슈다.
