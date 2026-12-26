# #388 보낸 지 7일 지난 익명 전체 채팅 메시지 매일 삭제

- 이슈: #388 · 담당: 현정 · 작성일: 2026-12-27

## 한 줄 요약

보낸 지 7일이 지난 익명 전체 채팅 메시지를 매일 새벽 4시에 지운다. (POL-CHAT-15)

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `ChatMessageCleanupScheduler` — 매일 새벽 4시 실행 |
| 바뀐 것 | `ChatMessageService` — `deleteMessagesCreatedBefore()` 추가 |
| 바뀐 것 | `ChatMessageRepository` — 삭제 쿼리 추가 |

## 흐름

```
매일 새벽 4시 → ChatMessageCleanupScheduler.deleteOldMessages()
     ① 한국 시각에서 7일을 빼서 기준 시각을 구한다
     → ChatMessageService.deleteMessagesCreatedBefore()
          ② created_at이 기준 시각보다 앞선 메시지를 지운다
     → 지운 개수를 로그에 남긴다
```

## 핵심 메서드

### `ChatMessageRepository.deleteAllCreatedBefore()`

- 하는 일: 기준 시각보다 먼저 보낸 메시지를 쿼리 한 번으로 지우고 지운 개수를 돌려준다.
- 왜: 메시지를 하나씩 읽어서 지우지 않고 DB에서 한 번에 지운다.

```java
@Modifying
@Query("delete from ChatMessage m where m.createdAt < :cutoff")
int deleteAllCreatedBefore(LocalDateTime cutoff);
```

## 헷갈리기 쉬운 것

- 하루에 한 번 지워서 메시지는 최대 8일 가까이 남는다.
- `created_at`은 서버 시각으로 저장하고 기준 시각은 한국 시각으로 구한다. 배포 서버는 `Dockerfile`의 `TZ=Asia/Seoul`로 둘이 같다.
- `created_at` 인덱스를 일부러 추가하지 않았다. 로컬 MySQL 8.4에서 8만 개 중 1만 개를 지울 때 인덱스가 없으면 49ms이고 있으면 41ms였다.

## 한계·다음 이슈

- 인덱스가 없어서 삭제하는 동안 새 메시지 저장이 기다린다. 메시지가 많아져 저장이 느려지면 인덱스를 다시 판단한다.
- 신고된 메시지를 남기는 규칙은 신고 기능을 만들 때 추가한다.
- `chat_nickname`은 지우지 않는다.
