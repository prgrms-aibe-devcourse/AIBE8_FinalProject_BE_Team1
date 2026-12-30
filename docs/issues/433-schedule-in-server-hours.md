# #433 서버가 켜져 있는 시간에 맞게 예약 작업 시각 바꾸기

- 이슈: #433, 담당: 태민, 작성일: 2026-12-30

## 한 줄 요약

배포 서버가 켜져 있는 9~18시에 맞춰 정리 작업을 낮으로 옮기고, NewsData.io와 사람인 수집 시각을 07:00, 19:00으로 바꿨다.

## 한 일

| 대상 | 전 | 후 | 바꾼 곳 |
| --- | --- | --- | --- |
| NewsData.io 수집 | 06:00, 18:00 | 07:00, 19:00 | `source.collect_cron` |
| 사람인 수집 | 06:00, 20:00 | 07:00, 19:00 | `source.collect_cron` |
| `ChatMessageCleanupScheduler` | 04:00 | 10:00 | `@Scheduled` |
| `DisabledSourceCleanupScheduler` | 04:00 | 10:00 | `@Scheduled` |
| `GeekNewsCleanupScheduler` | 04:00 | 10:00 | `@Scheduled` |
| `HnItemCleanupScheduler` | 04:00 | 10:00 | `@Scheduled` |
| `JobPostingCleanupScheduler` | 04:00 | 10:00 | `@Scheduled` |
| `MemberCleanupScheduler` | 04:00 | 10:00 | `@Scheduled` |
| `NewsCleanupScheduler` | 04:00 | 10:00 | `@Scheduled` |
| `PostImageCleanupScheduler` | 04:30 | 10:30 | `@Scheduled` |

- 수집 시각은 `V20261230_1640__change_api_collect_cron.sql`로 바꾼다. 출처의 `enabled` 값은 그대로다.
- 시각은 모두 한국 시간이다. 배포 이미지의 시간대가 `Asia/Seoul`이다.
- 정리 동작과 보관 기간은 그대로다.

## 왜 이렇게 했나

수집과 정리는 서버가 꺼져 있을 때의 결과가 다르다.

| 작업 | 예약 시각에 서버가 꺼져 있으면 | 그래서 |
| --- | --- | --- |
| 수집 | `CollectScheduler`가 켜질 때 놓친 수집을 한 번 실행한다 | 서버가 꺼져 있을 수 있는 07:00, 19:00에 두어도 된다 |
| 정리 | 다시 실행하지 않는다 | 서버가 늘 켜져 있는 낮으로 옮겼다 |

사진 정리는 회원 정리보다 30분 뒤에 돈다. 회원 정리가 탈퇴 회원의 글을 지운 뒤에 사진을 정리하는 순서를 지킨다.

## 흐름

```
전날 19:00, 당일 07:00  서버가 꺼져 있어 수집하지 못함
당일 09:00              서버가 켜짐
  → CollectScheduler.collectMissedSources()
       마지막 수집 시작 뒤의 첫 예약 시각이 지금보다 앞이면 수집을 한 번 실행
  → NewsDataFetchWindow.fromDate()
       마지막으로 성공한 수집의 시작 시각에서 13시간을 뺀 때부터 기사를 받음
당일 10:00              정리 작업 7개
당일 10:30              자유게시판 사진 정리
```

놓친 횟수를 세지 않고 놓친 것이 있는지만 보므로, 두 번을 놓쳐도 한 번만 수집한다. `CollectSchedulerTest`에 이 경우를 추가했다.

## 헷갈리기 쉬운 것

- 정리 시각은 코드의 `@Scheduled`에 있고, 수집 시각은 DB의 `source.collect_cron`에 있다.
- 예전 이슈 문서에 적힌 "새벽 4시"는 그때의 기록이라 고치지 않았다. 지금 시각은 이 문서를 본다.

## 한계·다음 이슈

- 저녁에 서버를 켜지 않은 날에는 NewsData.io 수집이 하루 한 번, 서버가 켜질 때만 돈다.
- 10:00이나 10:30에 서버가 꺼져 있으면 그날 정리는 건너뛴다. 지우지 못한 것은 다음 날 정리에서 지운다.
- 마지막 수집이 당일 06:00이고 07:00이 지난 뒤 배포하면, 새 시각 기준으로 07:00을 놓친 것으로 보고 서버가 켜질 때 한 번 더 수집한다. 처음 배포할 때만 생긴다.
