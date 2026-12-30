# #423 자유게시판 신고와 작성 제재

- 이슈: #423 · 담당: Luvys99 · 작성일: 2026-12-30

## 한 줄 요약

회원이 자유게시판의 글과 댓글을 신고하면 3명째에 자동으로 가려지고, 관리자가 승인하면 작성자가 경고 → 3일 → 7일 순서로 제재받는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/reports` — 글·댓글 신고 |
| API | `GET /api/sanctions/me` — 내 제재 상태 |
| API | `GET /api/admin/reports` — 처리하지 않은 신고 목록 (관리자) |
| API | `PATCH /api/admin/reports/{reportId}` — 승인·기각 (관리자) |
| 테이블 | `report`, `sanction` 추가. `post`, `comment`에 `hidden` 추가 |
| 바뀐 것 | `PostService`, `CommentService` — 가린 것은 목록과 상세에서 빼고, 정지된 회원의 쓰기와 고치기를 막는다 |

## 흐름

```
신고하기
 → 글·댓글을 잠근다 → 내용과 작성자를 report에 복사
 → 처리하지 않은 신고가 3건이면 hidden = true
   (내 글·공지 400, 이미 신고 409, 없거나 가려진 글 404)

관리자 처리
 → 승인: 가린다 + sanction 한 줄 추가
 → 기각: 다시 보인다
 → 같은 대상의 신고는 함께 처리된다 (이미 처리했으면 409)

정지된 회원이 글·댓글을 쓰거나 고치면
 → 403 WRITING_SUSPENDED_EXCEPTION + errors.suspendedUntil
```

## 핵심 메서드

### `ReportService.createReport`

- 하는 일: 신고를 저장하고, 3건이 되면 가린다
- 왜: 대상을 가장 먼저 잠근다. 세 명이 동시에 신고하면 서로의 신고를 못 보고 셋 다 1건으로 세기 때문이다

### `ReportRepository.handlePending`

- 하는 일: 처리하지 않은 신고만 한 문장으로 바꾸고, 바꾼 수를 돌려준다
- 왜: 관리자 여러 명이 동시에 승인해도 한 명만 1 이상을 받아서 제재가 한 번만 생긴다

### `SanctionType.next`

- 하는 일: 이미 받은 제재 수로 다음 단계를 정한다. 세 번째부터는 계속 7일이다

```java
return values()[(int) Math.min(previousCount, values().length - 1)];
```

## 다른 사람이 쓰는 법

- 다른 곳에서도 정지된 회원을 막으려면 `SanctionService.validateNotSuspended(memberId)`를 부른다.
- 전체 채팅 신고를 붙일 때는 `ReportTargetType`에 값을 더하고, `ReportService`의 `switch` 두 곳을 채운다. 채팅은 정책이 다르다 (5명, 24시간·72시간).

## 한계·다음 이슈

- 작성자가 글을 지우면 신고 목록에 제목과 내용은 남지만 사진은 보이지 않는다.
- 잘못 승인한 제재를 되돌리는 기능이 없다.
- 회원 목록과 관리자의 직접 제재는 만들지 않았다.
- 신고 기록은 신고당한 회원이 탈퇴하고 2주 뒤에 지운다. 탈퇴하지 않으면 계속 남는다.
