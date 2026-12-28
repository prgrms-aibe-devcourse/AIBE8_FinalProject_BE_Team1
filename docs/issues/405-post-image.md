# #405 자유게시판 사진 올리기

- 이슈: #405 · 담당: Luvys99 · 작성일: 2026-12-29

## 한 줄 요약

자유게시판 글에 사진을 5장까지 붙인다. 파일은 S3에 두고, 음란 사진은 올릴 때 Rekognition(AWS 사진 검사)으로 막는다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| API | `POST /api/posts/images` — 사진 한 장을 올리고 `imageId`와 `url`을 받는다 |
| API | `POST /api/posts`, `PATCH /api/posts/{postId}` — `imageIds`에 붙일 사진을 보일 순서대로 넣는다 |
| API | `GET /api/public/posts/{postId}` — 응답에 `images`가 생겼다 |
| 테이블 | `post_image` — 올린 회원, 붙은 글, S3에서 찾는 이름, 순서 |
| 새 클래스 | `PostImageService`, `PostImageStorage`(S3), `PostImageModerator`(Rekognition), `PostImageCleanupScheduler` |
| 공통 코드 | `GlobalExceptionHandler` — 파일이 너무 크면 413, 파일이 없으면 400 |

## 흐름

```
사진 올리기: POST /api/posts/images
 → PostImageService.createImage
     ① 파일 첫 바이트로 JPG·PNG 확인      아니면 400 INVALID_POST_IMAGE_EXCEPTION
     ② 하루 30장 확인                     넘으면 429 POST_IMAGE_LIMIT_EXCEPTION
     ③ post_image에 줄 저장 (post_id는 NULL)
     ④ Rekognition 검사                  음란 사진이면 400 ADULT_POST_IMAGE_EXCEPTION
     ⑤ S3에 저장                         ④⑤에서 AWS가 실패하면 503 POST_IMAGE_UNAVAILABLE_EXCEPTION
 → 201 { imageId, url }

글 저장: POST /api/posts { ..., imageIds: [7, 5] }
 → PostService → PostImageService.attachImages   없는 사진·남의 사진이면 404 POST_IMAGE_NOT_FOUND_EXCEPTION

매일 04:30: PostImageCleanupScheduler
 → 올린 지 하루가 지났고 글에 붙지 않은 사진을 DB와 S3에서 지운다
```

## 핵심 메서드

### `PostImageService.createImage()`

- 하는 일: 사진을 검사하고 저장한다.
- 왜: 줄을 AWS 요청보다 먼저 저장한다. 그래야 거절된 사진도 하루 장수에 들어가고, 중간에 실패해도 남은 파일을 정리가 찾아 지운다. AWS를 기다리는 동안 DB 연결을 붙잡지 않으려고 `@Transactional`은 붙이지 않았다.

```java
PostImage image = postImageRepository.save(new PostImage(memberId, key));
if (postImageModerator.isAdult(file)) {
    throw new BusinessException(ErrorCode.ADULT_POST_IMAGE_EXCEPTION);
}
postImageStorage.save(key, file, type);
```

### `PostImageService.deleteUnusedImage()`

- 하는 일: DB 줄을 지운 뒤 S3 파일을 지운다.
- 왜: S3에서 실패하면 예외가 나서 DB 줄도 되돌아간다. 다음 날 다시 지울 수 있다.

```java
if (postImageRepository.deleteUnattached(image.getId()) == 1) {
    postImageStorage.delete(image.getStorageKey());
}
```

## 다른 사람이 쓰는 법

- **내 컴퓨터:** AWS 설정이 없어도 서버와 테스트가 실행된다. 사진 올리기만 503으로 답한다. 사진까지 쓰려면 담당자에게 키를 받아 `aws configure --profile teum`으로 넣는다.
- **배포 서버:** 배포 전에 아래 세 가지를 준비한다.
  1. 운영용 S3 버킷을 만들고 서버 `.env`에 `POST_IMAGE_BUCKET=<버킷 이름>`을 넣는다. 없으면 사진 올리기만 503으로 답한다.
  2. 서버(EC2)의 IAM 역할에 그 버킷의 `posts/*`에 대한 `s3:PutObject`·`GetObject`·`DeleteObject`와 `rekognition:DetectModerationLabels`를 준다. 백엔드가 컨테이너 안에서 돌아서 인스턴스 메타데이터의 홉 제한을 2로 올려야 역할을 읽을 수 있다.
  3. nginx의 `client_max_body_size`를 `6m`으로 올린다. 기본값은 1MB라 그보다 큰 사진이 백엔드에 닿기 전에 막힌다.

## 헷갈리기 쉬운 것

- `url`은 1시간만 열린다(presigned URL). 버킷을 공개하지 않고, 백엔드가 서명한 주소로만 볼 수 있게 한다. 시간이 지나면 글을 다시 조회한다.
- 글을 지우면 `post_image` 줄은 남고 `post_id`만 비워진다(`ON DELETE SET NULL`). 줄까지 지우면 S3에서 지울 파일을 찾을 수 없다.

## 한계·다음 이슈

- 진짜 음란 사진으로 막히는지는 확인하지 않았다. AWS 문서의 `Explicit` 분류 이름과 가짜 검사기로만 확인했다.
- 백엔드는 사진의 촬영 위치 정보를 지우지 않는다. 프론트가 올리기 전에 지운다(프론트 이슈).
- 정치 사진은 막지 않는다. 신고 기능에서 처리한다.
- Rekognition 요금은 서울 리전에서 한 장에 $0.0012다(2026-12-29 기준).
