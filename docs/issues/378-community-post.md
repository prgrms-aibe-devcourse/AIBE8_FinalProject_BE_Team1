# #378 자유게시판 글 작성·조회·검색

- 이슈: #378 · 담당: 영서 · 작성일: 2026-12-28

## 한 줄 요약

로그인한 회원이 자유게시판에 글을 쓰고 고치고 지우며, 누구나 목록·상세를 보고 제목과 내용으로 검색한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `GET /api/public/posts?keyword=&cursor=` — 최신순 20개, 검색 |
| API | `GET /api/public/posts/{postId}` — 상세. 조회수 +1 |
| API | `POST /api/posts` — 쓰기 |
| API | `PATCH` · `DELETE /api/posts/{postId}` — 고치기·지우기 (작성자만) |
| 테이블 | `post` 추가. `member_block`에 `blocked_id` 인덱스 추가 |
| 새 클래스 | `PostService`, `AuthorService`(작성자 id → 이름), `CommunityMemberListener`(탈퇴 회원의 글 삭제) |
| 바뀐 것 | `MemberService.clearWithdrawnMembers()` — 정리한 회원을 `MembersClearedEvent`로 알린다 |
| 바뀐 것 | `MemberBlockService.getBlockRelatedMemberIds()` 추가 — 차단한 사이인 회원 id 목록 |
| 에러 | `POST_NOT_FOUND_EXCEPTION` (404), `PROFANITY_EXCEPTION` (400) |

## 흐름

```
POST /api/posts → PostController.createPost()
     → PostService.createPost()
          ① 탈퇴한 회원이 아닌지 확인 (404)
          ② 제목·내용에 욕설이 있는지 검사 (400)
          ③ 저장
     → 201

매일 새벽 4시 → MemberService.clearWithdrawnMembers() → MembersClearedEvent
     → CommunityMemberListener → 그 회원들의 글 삭제
```

## 핵심 메서드

### `PostRepository.increaseViewCount()`

- 하는 일: 조회수를 1 올린다. 글이 없으면 0을 돌려준다
- 왜: 자바에서 읽고 더해 저장하면 동시에 볼 때 하나가 사라진다. DB가 바로 더하게 한다

```java
@Query("update Post p set p.viewCount = p.viewCount + 1 where p.id = :postId")
```

### `Post`의 `@DynamicUpdate`

- 하는 일: 글을 고칠 때 바뀐 칸만 저장한다
- 왜: JPA는 원래 모든 칸을 다시 저장한다. 글을 고치는 동안 오른 조회수가 옛 값으로 돌아간다. 이 줄을 빼면 `PostViewCountTest`가 실패한다

### `PostRepository.findPage()`

- 하는 일: `beforeId`보다 오래된 글 중 검색어가 들어 있고 차단한 사이가 아닌 회원의 글을 최신순으로 가져온다
- 왜 `like`가 아니라 `locate`인가: `like`에서는 `%`·`_`가 "아무 글자"라는 뜻이라 "100%"를 찾으면 "1000"도 나온다

## 다른 사람이 쓰는 법

- 여러 회원을 한 번에 거를 때는 `MemberBlockService.getBlockRelatedMemberIds(memberId)`를 쓴다
- 탈퇴 2주 뒤에 회원 데이터를 지워야 하는 도메인은 `MembersClearedEvent`를 듣는다. 회원 정리와 같은 트랜잭션이라 실패하면 회원 정리도 취소된다
- 고치기는 제목·내용·출처 링크를 모두 보낸다. `sourceUrl`을 빼면 링크가 지워진다

## 헷갈리기 쉬운 것

- 차단한 사이인 회원의 글은 403이 아니라 404다. 403이면 차단당한 사실이 드러난다. 로그인하지 않으면 보인다
- 탈퇴한 회원의 글은 `author.memberId`가 `null`이다

## 한계·다음 이슈

- 새로고침해도 조회수가 오른다. 같은 사람인지 확인하지 않는다
- 검색은 글을 하나씩 훑는다. 글이 수만 개가 되어 느려지면 FULLTEXT 인덱스로 바꾼다
- 글 도배 제한은 없다
- 지운 글은 되돌릴 수 없다. 신고된 글의 증거를 남길지는 신고 이슈에서 정한다
- 댓글 #379, 좋아요 #380
