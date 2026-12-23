# #314 옛 구독한 기사 목록 API(GET /api/news/subscriptions) 삭제

- 이슈: #314, 담당: 태민, 작성일: 2026-12-23

## 한 줄 요약

프론트 구독한 기사 파일이 키워드별 블록 API(#296)로 바뀌어(FE PR #226) 더 부르지 않는 옛 `GET /api/news/subscriptions`와 그것만 쓰던 코드, 테스트를 지운다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 지운 API | `GET /api/news/subscriptions`: 구독한 키워드가 하나라도 붙은 대표 기사를 한 목록으로 주던 API |
| 지운 메서드 | `NewsController.getSubscribedNews`, `NewsControllerDocs.getSubscribedNews`, `NewsListService.getSubscribedNews` |
| 지운 메서드 | `SubscriptionService.findSubscribedKeywordIds`: 옛 API만 불렀다 |
| 지운 테스트 | `NewsControllerTest`의 `/api/news/subscriptions` 2개, `NewsListServiceTest`의 `getSubscribedNews` 8개와 `subscribe(...)` 도움 메서드, `SubscriptionServiceTest`의 `findSubscribedKeywordIds` 2개 |
| 남긴 것 | `NewsArticleRepository.findSubscribed`, `NewsListService.subscribedNextCursor`: 블록 API와 키워드별 목록 API가 같이 쓴다 |

## 흐름

남은 구독 기사 API 두 개는 바뀌지 않았다.

```
GET /api/news/subscriptions/blocks
  → NewsListService.getSubscribedBlocks
       구독 목록 순서대로 키워드마다 countSubscribed + findSubscribed(키워드 하나, 5개)

GET /api/news/subscriptions/{keywordId}/articles?cursor=
  → NewsListService.getKeywordNews
       커서 해석 (실패하면 400 NEWS_INVALID_CURSOR_EXCEPTION)
       구독 확인 (아니면 404 SUBSCRIPTION_NOT_FOUND_EXCEPTION)
       findSubscribed(키워드 하나, 21개) → subscribedNextCursor로 다음 커서

GET /api/news/subscriptions (지움)
  → 컨트롤러 매핑이 없다. OpenAPI 문서(/v3/api-docs)에도 나오지 않는다
```

## 한계·다음 이슈

- 지금 배포된 FE는 아직 옛 API를 부른다. 배포 서버 FE가 #226으로 바뀐 뒤에 머지한다.
- `findSubscribed`는 키워드 id 목록을 받지만, 남은 호출은 모두 키워드 하나(`List.of(keywordId)`)만 넘긴다. 시그니처는 이슈 범위대로 그대로 두었다.
- 지운 서비스 테스트 중 "구독 목록에는 실시간 기준선이 걸리지 않는다"를 따로 보던 테스트는 키워드별 목록 쪽에 같은 테스트가 없다. 블록 섞임, 대표만, 같은 시각 정렬은 남은 테스트가 본다.
- `CursorResponse.empty()`는 이제 main 코드에서 부르는 곳이 없다. global 패키지라 손대지 않았다.
- 노션 API 명세서에서 옛 API를 지우는 일은 따로 해야 한다.
