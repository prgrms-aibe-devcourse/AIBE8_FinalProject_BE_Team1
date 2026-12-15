# #152 원문 링크로 기존 글 존재 여부 조회

- 이슈: #152 · 담당: 현정 · 작성일: 2026-12-14

## 한 줄 요약

출처와 상관없이 같은 원문 링크의 글이 있는지 확인하는 `ArticleService.existsByLink()`를 만들고 `article.link`에 인덱스를 추가했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| Flyway | `V20261214_2334__alter_article_link_index.sql`로 `link`를 `varchar(500)`으로 줄이고 `idx_article_link` 인덱스를 추가했다. |
| Article | `link` 칸 길이를 500으로 바꾸고 `@Table`에 `idx_article_link`를 적었다. 클래스 설명 주석을 지웠다. |
| ArticleSaveRequest | `link` 길이 검사를 500자로 바꿨다. |
| ArticleRepository | `existsByLink(String link)`를 추가했다. |
| ArticleService | `existsByLink(String link)`를 추가했다. |
| ArticleServiceTest | 501자 링크 저장 거부와 `existsByLink()` 결과를 검증한다. |

## 흐름

```text
news 도메인 → ArticleService.existsByLink(link)
               └─ ArticleRepository.existsByLink(link)
                    └─ idx_article_link로 같은 link 행 조회
                         ├─ 있음 → true
                         └─ 없음 → false
```

## 핵심 결정

### link 길이 500자

`link`가 `varchar(1000)`이고 `utf8mb4`라서 최대 4000바이트였다.
MySQL 8 InnoDB 인덱스 키는 최대 3072바이트라서 `link` 전체 인덱스를 만들 수 없었다.
500자는 최대 2000바이트라서 전체 인덱스를 만들 수 있다.
2026-12-14에 RSS 출처 피드의 가장 긴 링크는 162자였고 태민님이 확인한 NewsData 링크는 최대 140자였다.

### 링크 비교 방식

받은 링크를 다듬지 않고 그대로 비교한다.
http와 https 차이나 끝의 슬래시(/) 차이는 다른 링크로 본다.
`article`의 정렬 규칙이 `utf8mb4_0900_ai_ci`라서 대소문자만 다른 링크는 같은 링크로 나온다.

### 빈 값 처리

`null`이나 빈 문자열을 따로 검사하지 않는다.
NewsData 쪽은 `NewsDataArticleFilter`에서 빈 링크를 미리 거른다.
`null`이 들어와도 `false`를 돌려준다.

## 다른 사람이 쓰는 법

`ArticleService`를 주입하고 `existsByLink(link)`를 호출한다.
저장할 때는 `existsByLink()`로 다른 출처의 같은 기사를 거르고 `saveIfAbsent()`로 같은 출처의 같은 guid를 거른다.
링크 표기를 다듬어 저장한다면 조회할 때도 같은 방식으로 다듬은 링크를 넘긴다.
501자 이상 링크는 저장 검사에서 `INVALID_INPUT_EXCEPTION`으로 거부된다.

## 확인 결과

`./gradlew spotlessCheck test`를 실행해 전체 테스트 418개가 통과했다.

로컬 MySQL에서 Flyway가 `20261214.2334`를 적용했고 `link`가 `varchar(500)`이 되고 `idx_article_link`가 생긴 것을 확인했다.

가짜 글 1만 개를 트랜잭션 안에 넣고 `EXPLAIN`을 실행한 뒤 `ROLLBACK`했다.

| 비교 | type | key | 읽을 행 수 |
| --- | --- | --- | --- |
| 인덱스 사용 | `ref` | `idx_article_link` | 1 |
| 인덱스를 끈 경우 | `ALL` | `NULL` | 10000 |

## 한계·다음 이슈

- 운영 DB에 501자 이상 링크가 있으면 Flyway의 `ALTER TABLE`이 실패한다. 배포 전에 운영 DB의 최대 링크 길이를 확인한다.
- 링크 표기를 맞추는 처리가 필요해지면 저장과 조회에 같은 규칙을 정한다.
