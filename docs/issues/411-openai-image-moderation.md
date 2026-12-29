# #411 사진 검사를 Rekognition에서 OpenAI로 바꾸기

- 이슈: #411 · 담당: Luvys99 · 작성일: 2026-12-29

## 한 줄 요약

자유게시판 사진을 올릴 때 하는 음란 사진 검사를 AWS Rekognition에서 OpenAI Moderation API로 바꿨다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `PostImageModerator` — Rekognition 대신 OpenAI를 부른다. `isAdult`가 사진 종류(`PostImageType`)도 받는다 |
| 새 클래스 | `OpenAiModerationResponse` — OpenAI 응답에서 `sexual` 값만 받는다 |
| 환경 변수 | `OPENAI_API_KEY` 추가 |
| 지운 것 | `software.amazon.awssdk:rekognition` 라이브러리 |

사진 저장(S3)과 API 주소, 응답은 그대로다.

## 흐름

```
사진 올리기: POST /api/posts/images
 → PostImageService.createImage
     → PostImageModerator.isAdult(file, type)
          ① 사진을 base64 글자로 바꿔 OpenAI에 보낸다
          ② 못 읽는 사진이라고 답하면          400 INVALID_POST_IMAGE_EXCEPTION
          ③ 키 오류·한도 초과·장애·결과 없음    503 POST_IMAGE_UNAVAILABLE_EXCEPTION
          ④ sexual이 true면                    400 ADULT_POST_IMAGE_EXCEPTION
     → S3에 저장
```

## 핵심 메서드

### `PostImageModerator.isAdult()`

- 하는 일: 성적인 사진이면 `true`를 준다. 검사하지 못하면 예외를 던진다.
- 왜: 새 AWS 계정은 조직 정책(SCP, 계정 위에서 거는 제한)이 Rekognition을 막는다. IAM 권한을 고쳐도 풀리지 않아 모든 사진이 503으로 거절됐다.
- 왜 `flagged`를 안 쓰나: `flagged`는 폭력 같은 다른 분류에 걸려도 `true`다. 우리는 음란 사진만 막는다.

```java
return response.results().getFirst().categories().sexual();
```

### `OpenAiModerationResponse.Categories`

- 하는 일: `sexual` 값을 `Boolean`으로 받는다.
- 왜: `boolean`이면 값이 빠진 응답이 `false`(통과)가 된다. `null`로 받아서 503으로 거절한다.

## 다른 사람이 쓰는 법

- `.env`에 `OPENAI_API_KEY`를 넣는다. 없어도 서버와 테스트는 실행되고, 사진 올리기만 503으로 답한다.
- `@AutoConfigureMockRestServiceServer`를 쓰는 테스트는 `RestClient`가 하나여야 한다. `PostImageModerator`를 `@MockitoBean`으로 바꿔 둔다.

## 한계·다음 이슈

- 사진이 OpenAI로 전송된다.
- 무료 등급은 1분에 250번, 하루 5,000번까지다(2026-12-29 기준). 넘으면 503이다.
- 배포 서버의 키가 만료되면 사진 올리기가 503이 된다. 만료 전에 `.env`를 바꾸고 컨테이너를 다시 만든다.
- 실제 음란 사진으로는 확인하지 않았다. 막는 동작은 가짜 응답을 쓰는 테스트로 확인했다.
