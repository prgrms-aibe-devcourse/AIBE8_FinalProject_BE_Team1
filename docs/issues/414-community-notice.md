# #414 자유게시판 공지 고정과 관리자 글·댓글 삭제

- 이슈: #414 · 담당: Luvys99 · 작성일: 2026-12-29

## 한 줄 요약

관리자가 자유게시판 맨 위에 공지를 하나 고정하고, 규칙을 어긴 글과 댓글을 지울 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/posts/notices` — 고정한 공지. 없으면 빈 배열 |
| API | `PUT` · `DELETE /api/admin/posts/{postId}/notice` — 공지로 고정, 고정 풀기 |
| API | `DELETE /api/admin/posts/{postId}`, `DELETE /api/admin/comments/{commentId}` — 관리자 삭제 |
| 새 클래스 | `CommunityAdminController` — 위 관리자 API |
| DB | `post.notice` 칸 추가 |
| 바뀐 것 | 글 목록과 상세 응답에 `isNotice` 추가 |

## 흐름

```
PUT /api/admin/posts/{postId}/notice
 → SecurityConfig: ADMIN이 아니면 403
 → PostService.changeNotice
     ① 글이 없으면 404 POST_NOT_FOUND_EXCEPTION
     ② PostRepository.changeNotice: 이 글만 공지로 남긴다
```

## 핵심 메서드

### `PostRepository.changeNotice()`

- 하는 일: 이 글은 공지로, 앞서 고정한 글은 일반 글로 바꾼다.
- 왜: 한 문장으로 바꿔서 관리자 둘이 동시에 고정해도 공지가 둘이 되지 않게 한다. 글의 수정 시각도 바뀌지 않는다.

```java
update Post p set p.notice = case when p.id = :postId then true else false end
where p.notice = true or p.id = :postId
```

### `PostService.getVisiblePost()`

- 바뀐 것: 공지는 글쓴이와 차단한 사이여도 보여 준다.
- 왜: 이용 규칙은 모두가 봐야 한다.

## 다른 사람이 쓰는 법

- 관리자는 `member.role`이 `ADMIN`인 회원이다. 권한은 DB에서 바꾸고, 다시 로그인하면 적용된다.

## 한계·다음 이슈

- 관리자가 지운 기록은 남지 않고, 글쓴이에게 알리지 않는다.
- 동시에 고정하는 경우는 테스트하지 않았다.
