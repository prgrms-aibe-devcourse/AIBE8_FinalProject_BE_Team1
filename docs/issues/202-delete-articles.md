# #202 article id 목록으로 글 삭제

- 이슈: #202 · 담당: 현정 · 작성일: 2026-12-17

## 한 줄 요약

글 ID 목록을 받아 `article`에서 일치하는 글을 한 번에 지우고 지운 수를 돌려준다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| ArticleRepository | `deleteAllByIds()`로 ID 목록의 글을 DELETE 한 번으로 지운다. |
| ArticleService | `deleteArticles()`로 글을 지우고 지운 수를 돌려준다. |
| ArticleServiceTest | 받은 ID의 글만 지우고 실제로 지운 수를 돌려주는지 검증한다. |
| ArticleDeleteTest | 빈 목록이면 저장소를 호출하지 않는지 검증한다. |

## 흐름

```text
ArticleService.deleteArticles(articleIds)
  ├─ 빈 목록 → 저장소 호출 없이 0 반환
  └─ ID 있음 → ArticleRepository.deleteAllByIds(articleIds)
                 ├─ 성공 → 지운 행 수 반환 (없는 ID는 세지 않음)
                 └─ DB 오류 → 호출한 쪽에 그대로 전파
```

## 핵심 메서드

### ArticleService.deleteArticles()

서비스 클래스가 읽기 전용 트랜잭션이라 이 메서드에는 `@Transactional`을 따로 붙인다.
출처 종류는 확인하지 않는다.
이 메서드는 받은 ID의 글을 지우기만 한다.

```java
if (articleIds.isEmpty()) return 0;
return articleRepository.deleteAllByIds(articleIds);
```

### ArticleRepository.deleteAllByIds()

글을 먼저 조회하지 않고 DELETE 한 번으로 지운다.
반환 타입을 `int`로 두면 지운 행 수를 받는다.

```java
@Modifying
@Query("delete from Article a where a.id in :articleIds")
int deleteAllByIds(List<Long> articleIds);
```

## 다른 사람이 쓰는 법

`ArticleService`를 주입하고 `deleteArticles(articleIds)`를 호출한다.
각 도메인 담당자가 지울 글의 ID를 골라서 넘긴다.
없는 ID가 섞여 있어도 예외 없이 있는 글만 지운다.
한 번에 넘기는 ID 수는 제한하지 않는다.
`article`만 지우므로 `news_article` 같은 도메인 테이블의 행은 부르는 쪽이 지운다.

## 헷갈리기 쉬운 것

- `@Modifying`: `@Query`에 적은 문장이 조회가 아니라 변경이라고 Spring Data JPA에 알린다.
- 이 DELETE는 영속성 컨텍스트(트랜잭션 동안 조회한 엔티티를 보관하는 곳)를 거치지 않는다.
  같은 트랜잭션에서 이미 조회한 글은 지운 뒤에도 `findById()`로 조회될 수 있다.

## 한계·다음 이슈

- 지운 글이 RSS 피드에 남아 있으면 다음 수집 때 다시 저장될 수 있다.
- 3일이 지난 뉴스를 골라 이 메서드를 호출하는 배치는 뉴스 담당(태민)이 만든다.

## 확인 결과

Java 25에서 다음 명령을 실행해 통과했다.

```bash
./gradlew spotlessCheck test
```

글 3개 중 2개의 ID와 없는 ID 1개를 넘기면 2를 돌려주고 나머지 글 1개가 남는 것을 확인했다.
빈 목록이면 저장소를 호출하지 않고 0을 돌려주는 것을 확인했다.
SQL 로그에서 SELECT 없이 DELETE가 한 번만 나가는 것을 확인했다.
