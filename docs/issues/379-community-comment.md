# #379 자유게시판 댓글

- 이슈: #379 · 담당: 영서 · 작성일: 2026-12-28

## 한 줄 요약

로그인한 회원이 자유게시판 글에 댓글을 쓰고 고치고 지우며, 글 목록과 상세에 댓글 수가 나온다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/posts/{postId}/comments?cursor=` — 오래된 순 20개 |
| API | `POST /api/posts/{postId}/comments` — 쓰기 |
| API | `PATCH` · `DELETE /api/comments/{commentId}` — 고치기·지우기 (작성자만) |
| 테이블 | `comment` 추가. 글이 지워지면 DB가 댓글도 지운다 |
| 새 클래스 | `CommentService`, `CommentCount`(글 하나의 댓글 수) |
| 바뀐 것 | 글 목록·상세 응답에 `commentCount` 추가 |
| 바뀐 것 | `AuthorService.getHiddenMemberIds()` — 차단한 사이인 회원. 글과 댓글이 같이 쓴다 |
| 바뀐 것 | `CommunityMemberListener` — 탈퇴 2주 뒤 댓글도 지운다 |
| 에러 | `COMMENT_NOT_FOUND_EXCEPTION` (404) |

## 흐름

```
POST /api/posts/{postId}/comments → CommentController.createComment()
     → CommentService.createComment()
          ① 탈퇴한 회원이 아닌지 확인 (404)
          ② 글이 있고 차단한 사이가 아닌지 확인 (404)
          ③ 욕설이 있는지 검사 (400)
          ④ 저장 (그 사이 글이 지워졌으면 409)
     → 201
```

## 핵심 메서드

### `PostService.getVisiblePost()`

- 하는 일: 보는 사람에게 보이는 글을 돌려준다. 글이 없거나 차단한 사이면 404
- 왜: 글 상세와 댓글이 같은 기준을 써야 한다. 한쪽만 막으면 차단한 사람의 글이 댓글로 드러난다

### `CommentRepository.countByPostIds()`

- 하는 일: 글 여러 개의 댓글 수를 쿼리 한 번으로 센다
- 왜 `post`에 저장하지 않나: 탈퇴 정리 때마다 숫자를 맞춰야 하고, 차단한 사람의 댓글은 보는 사람마다 빼야 한다

```java
where c.postId in :postIds
and c.memberId not in :hiddenMemberIds
group by c.postId
```

## 헷갈리기 쉬운 것

- `ON DELETE CASCADE`: 글이 지워지면 DB가 그 글의 댓글도 지운다. 자바에서 지우면, 지우는 순간에 달린 댓글이 주인 없이 남을 수 있다
- 차단한 사이면 댓글 수에서도 뺀다. 그래서 같은 글이라도 보는 사람마다 `commentCount`가 다를 수 있다
- 글쓴이도 남의 댓글은 지울 수 없다

## 한계·다음 이슈

- 지운 글과 댓글은 되돌릴 수 없다. 신고가 들어오면 그때 내용과 작성자를 신고 테이블에 복사해 둔다 (신고 이슈)
- 신고되기 전에 지우면 증거가 남지 않는다. 지운 글을 며칠 보관할지는 신고 이슈에서 정한다
- 댓글 도배 제한은 없다
- 좋아요 #380
