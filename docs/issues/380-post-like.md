# #380 자유게시판 글 좋아요

- 이슈: #380 · 담당: 영서 · 작성일: 2026-12-28

## 한 줄 요약

로그인한 회원이 자유게시판 글에 좋아요를 누르고 취소하며, 글 목록과 상세에 좋아요 수가 나온다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/posts/{postId}/likes` — 누르기 |
| API | `DELETE /api/posts/{postId}/likes` — 취소 |
| 테이블 | `post_like` 추가. 글과 회원 조합은 하나만 저장된다. 글이 지워지면 DB가 좋아요도 지운다 |
| 새 클래스 | `PostLikeService` — 누르기·취소, 탈퇴한 회원의 좋아요 삭제 |
| 바뀐 것 | 글 목록 응답에 `likeCount`, 상세 응답에 `likeCount`·`isLiked` 추가 |
| 바뀐 것 | `CommentCount` → `CountPerPost`로 이름 변경. 댓글 수와 좋아요 수가 같이 쓴다 |
| 바뀐 것 | `CommunityMemberListener` — 탈퇴 2주 뒤 좋아요도 지운다 |

## 흐름

```
POST /api/posts/{postId}/likes → PostLikeController.createLike()
     → PostLikeService.createLike()
          ① 글을 잠근다. 같은 글의 다른 좋아요 요청은 여기서 기다린다
          ② 탈퇴한 회원이 아닌지 확인 (404)
          ③ 글이 있고 차단한 사이가 아닌지 확인 (404)
          ④ 아직 누르지 않았으면 저장
     → 200 {"likeCount": 1, "isLiked": true}
```

취소도 ①과 ③을 거친 뒤 좋아요를 지운다. 이미 누른 글을 또 누르거나 누르지 않은 글을 취소해도 200이다.

## 핵심 메서드

### `PostLikeService.createLike()`

- 하는 일: 좋아요를 저장하고 지금 좋아요 수를 돌려준다
- 왜 글을 가장 먼저 잠그나: 다른 조회를 먼저 하면, 기다리는 동안 저장된 좋아요가 보이지 않아 중복 저장 에러가 난다

```java
postRepository.findByIdForUpdate(postId);
...
if (!postLikeRepository.existsByPostIdAndMemberId(postId, memberId)) {
    postLikeRepository.save(new PostLike(postId, memberId));
}
```

### `PostLikeRepository.countByPostIds()`

- 하는 일: 글 여러 개의 좋아요 수를 쿼리 한 번으로 센다
- 왜 `post`에 저장하지 않나: 댓글 수와 같은 방식이다. 저장해 두면 탈퇴 정리 때마다 숫자를 맞춰야 한다

## 헷갈리기 쉬운 것

- 차단한 회원이 누른 좋아요도 센다. 댓글과 달리 누가 눌렀는지 보이지 않는다
- 자기 글에도 누를 수 있다
- 로그인하지 않았으면 `isLiked`는 항상 false다

## 한계·다음 이슈

- 같은 글의 좋아요는 한 번에 하나씩 처리한다. 한 글에 많이 몰리면 응답이 늦어질 수 있다
- 댓글 좋아요는 없다
