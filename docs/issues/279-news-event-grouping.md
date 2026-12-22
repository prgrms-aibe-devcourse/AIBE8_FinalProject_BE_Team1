# #279 뉴스 블록 같은 사건 기사 묶기 (COLLECT-04)

- 이슈: #279, 담당: 태민, 작성일: 2026-12-22

## 한 줄 요약

NewsData 기사(뉴스 블록)를 저장할 때 제목 명사(#276)로 최근 24시간 사건과 비교해, 같은 사건이면 묶어서 대표가 아니게 하고 없으면 새 사건의 대표로 둔다. 목록은 대표 기사만 보여 주므로 같은 사건 기사가 하나만 보인다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `NewsEventService.assign(article, title)`: 사건 판정 후 `startEvent` 또는 `joinEvent` |
| 엔티티 | `NewsArticle.startEvent(event)` 대표 true, `joinEvent(event)` 대표 false |
| 새 쿼리 | `NewsEventRepository.findAllByBlockAndCreatedAtAfter(block, since)` |
| 매퍼 | `NewsMapper.toNewsEvent(Block, String)` |
| 바뀐 것 | `NewsArticleService.register`: 거르기를 통과한 뒤, news_article 저장 직전에 `assign` |
| 마이그레이션 | `V20261222_1300__add_news_event_block_created_index.sql`: news_event (block, created_at) 인덱스 |

## 흐름

```
NewsArticleService.register(newsArticle, title, ...)   (기사 하나가 한 트랜잭션, #222)
  → 이미 있으면 SKIPPED, 거르기에 걸리면 EXCLUDED
  → NewsEventService.assign(article, title)
       ① 뉴스 블록이 아니면 끝 (실시간 블록은 사건 없음)
       ② TitleNounExtractor.extract(title) → 흔한 명사(투자, 유치, 시리즈, 출시, 선정, 지원, 확대)를 뺀 핵심 명사
       ③ 핵심 명사가 2개 미만이면 사건 없이 끝 (혼자 대표)
       ④ 같은 블록, 24시간 안에 생긴 사건과 비교: 공통 2개 이상이고 작은 쪽의 40% 이상
          여러 개면 비율 → 공통 수 → id 작은 쪽
       ⑤ 맞으면 joinEvent (대표 false)
          없으면 새 사건 저장(rep_nouns) 후 startEvent (대표 true)
  → news_article, 카테고리, 태그 저장   (실패하면 ⑤의 새 사건도 함께 롤백)
```

## 핵심 메서드

### `NewsEventService.assign(article, title)`

- 하는 일: 기사를 사건에 넣거나 새 사건을 만든다.
- 왜: 판정 기준과 근거는 설계 결정 댓글에 있다. 작은 쪽 분모는 언론사마다 제목 길이가 달라서, 짧은 제목이 긴 제목에 얼마나 들어 있는지를 본다.

```java
Set<String> keyNouns = withoutGeneric(titleNounExtractor.extract(title));
if (keyNouns.size() < MIN_COMMON) return;
Optional<NewsEvent> matched = findBestMatch(article.getBlock(), keyNouns);
// 있으면 joinEvent, 없으면 새 사건 저장 후 startEvent
```

### `NewsEventService.findBestMatch(block, keyNouns)`

- 하는 일: 24시간 안 사건 중 기준을 넘는 것 하나를 고른다.
- 왜: 비율, 공통 수는 판정 기준과 같은 잣대라 "가장 많이 겹친 사건"으로 설명된다. 마지막 id 순서는 같은 입력에 항상 같은 결과를 내기 위해서다.

```java
.filter(match -> match.common() >= MIN_COMMON && match.ratio() >= MIN_RATIO)
.max(Comparator.comparingDouble(EventMatch::ratio)
        .thenComparing(EventMatch::common)
        .thenComparing(match -> match.event().getId(), Comparator.reverseOrder()))
```

## 헷갈리기 쉬운 것

- **startEvent와 joinEvent**: 새 사건을 만든 기사는 `startEvent`로 대표(true)가 되고, 이미 있는 사건에 들어간 기사는 `joinEvent`로 대표가 아니다(false). 목록 쿼리는 `is_representative = true`만 보므로 합류한 기사는 목록에서 빠진다.
- **공통 명사는 `retainAll`(교집합)**: `new HashSet<>(nouns).retainAll(eventNouns)`는 둘 다 있는 명사만 남긴다. `addAll`을 쓰면 합집합이 되어 비율이 100%를 넘고 모두 묶인다.
- **흔한 명사는 비교할 때만 뺀다**: rep_nouns에는 빼기 전 명사를 그대로 저장하고, 비교할 때 양쪽에서 빼낸다. 흔한 명사 목록을 바꿔도 예전 사건과 새 기준으로 다시 비교할 수 있다.
- **동시성을 막지 않는 근거**: 뉴스 블록에 쓰는 건 NewsData 수집기 하나이고, 한 회차 안에서 기사를 한 건씩 차례로 저장한다(#222). 회차는 하루 두 번이라 겹치지 않는다. 그래서 두 기사가 동시에 같은 사건을 만드는 일이 없다. 수집을 병렬로 바꾸거나 실시간 블록도 묶게 되면 다시 본다.
- **created_at과 비교 시각은 같은 시계여야 한다**: news_event.created_at은 `BaseEntity`의 `@PrePersist`가 `LocalDateTime.now()`(JVM 기본 시간대)로 넣는다. 그래서 24시간 기준도 `LocalDateTime.now().minus(WINDOW)`로 잡는다. 한쪽만 서울 시각으로 바꾸면 서버 시간대가 UTC일 때 24시간이 15시간이 된다.
- **마이그레이션 파일 이름**: Flyway는 `V<버전>__<설명>.sql`에서 버전을 숫자로 읽는다. `V20261222_1300`은 20261222.1300이 된다. 버전 자리에 숫자가 아닌 글자가 들어가면 서버 시작이 실패한다.
- **rep_nouns 500자**: 정렬한 명사를 공백으로 잇고, 다음 명사를 넣으면 500자를 넘을 때 멈춘다. 첫 명사 앞에는 구분자가 없으므로 길이에 더하지 않는다.

## 한계·다음 이슈

- 묶일 때 대표 다시 고르기(언론사 등급, 요약 유무, 먼저 발행 순, COLLECT-P28)와 3일 정리의 대표 재선정, 빈 사건 삭제는 다음 이슈다. 지금은 먼저 들어온 기사가 대표로 남는다.
- 사전에 없는 이름 때문에 놓치는 쌍이 있다. "네이버페이"와 "경과원" 쌍은 같은 사건인데 이름이 잘려(네이버, 페이 / 경과) 공통 명사가 스타트업, 투자, 유치뿐이다. 흔한 명사(투자, 유치)를 빼면 스타트업 하나만 남아 묶이지 않는다.
- 흔한 명사 목록(7개)은 12/24 실제 데이터로 조정한다.
- 배포 이미지(`eclipse-temurin:25-jre`)의 기본 시간대는 UTC이고, 저장소에는 TZ 설정이 없다. 서버 `.env`에 TZ가 없으면 팀 전체 `created_at`이 UTC로 저장된다. 사건 묶기는 같은 시계로 비교해서 맞지만, 팀장님께 확인을 요청한다.
