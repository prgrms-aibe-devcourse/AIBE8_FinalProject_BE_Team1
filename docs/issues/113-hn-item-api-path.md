# #113 Hacker News 조회 API 주소를 명세대로 바꾸기

- 이슈: #113 · 담당: 지웅 · 작성일: 2026-12-10

## 한 줄 요약

Hacker News 인기글·최신글 조회 API 주소를 API 명세서와 같은 `/api/public/tech-feeds/hacker-news/...`로 바꿨다. 응답과 동작은 그대로다.

## 한 일

| 종류 | 이전 | 이후 |
| --- | --- | --- |
| API | `GET /api/public/hn-items/top` | `GET /api/public/tech-feeds/hacker-news/top` |
| API | `GET /api/public/hn-items/latest` | `GET /api/public/tech-feeds/hacker-news/latest` |
| 바뀐 것 | `HnItemController`의 `@RequestMapping` | 한 줄 |
| 테스트 | `HnItemControllerTest` | 요청 주소 5곳 |

## 흐름

```
GET /api/public/tech-feeds/hacker-news/top    → HnItemController.getTopItems()    → 200 + 순위순 목록
GET /api/public/tech-feeds/hacker-news/latest → HnItemController.getLatestItems() → 200 + 최신 30개
GET /api/public/hn-items/...(옛 주소)          → 404 PATH_NOT_FOUND_EXCEPTION
```

- 서비스·응답 모양은 #78 그대로다. 흐름 설명은 `docs/issues/78-hn-item-api.md`를 본다.
- 주소 앞부분이 `/api/public/**`라서 SecurityConfig는 고치지 않았다.

## 다른 사람이 쓰는 법

- 프론트는 HN 두 블록의 요청 주소를 위 표의 "이후"로 바꾼다. 옛 주소는 남기지 않았다(배포 전이라).
- 테크 피드의 다른 출처(GeekNews)도 같은 모양 `/api/public/tech-feeds/<출처>/...`를 따른다(API 명세서).

## 한계·다음 이슈

- `docs/issues/78-hn-item-api.md`는 그때 한 일의 기록이라 옛 주소를 그대로 둔다.
