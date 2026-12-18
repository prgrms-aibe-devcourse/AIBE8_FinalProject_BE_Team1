# #141 article id 목록으로 글 내용 읽기

- 이슈: #141 · 담당: 현정 · 작성일: 2026-12-14

## 한 줄 요약

글 ID 목록으로 글 ID와 출처 ID와 제목과 요약과 링크와 발행 시각을 조회한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| ArticleContent | 조회한 여섯 값을 전달하는 DTO이다. |
| ArticleMapper | `toContentList()`로 글 목록을 DTO 목록으로 변환한다. |
| ArticleService | `findArticleContents()`로 여러 글을 조회한다. |
| ArticleServiceTest | 실제 DB에서 조회한 필드와 없는 ID 제외를 검증한다. |
| ArticleContentQueryTest | 빈 목록의 저장소 미호출과 DB 오류 전파를 검증한다. |

## 흐름

```text
ArticleService.findArticleContents(articleIds)
  ├─ 빈 목록 → 저장소 호출 없이 빈 목록 반환
  └─ ID 있음 → ArticleRepository.findAllById(articleIds)
                 ├─ 성공 → ArticleMapper.toContentList() → DTO 목록 반환
                 └─ DB 오류 → 호출한 쪽에 그대로 전파
```

## 핵심 메서드

### ArticleService.findArticleContents()

기존 목록 조회와 MapStruct 변환을 재사용한다.
목록의 반복 변환은 매퍼에 맡겨 서비스에는 조회와 반환 흐름만 둔다.
빈 목록이면 조회하지 않는다는 조건을 서비스에 명시한다.
서비스 클래스의 읽기 전용 트랜잭션을 적용한다.

```java
if (articleIds.isEmpty()) return List.of();
return articleMapper.toContentList(articleRepository.findAllById(articleIds));
```

## 다른 사람이 쓰는 법

`ArticleService`를 주입하고 `findArticleContents(articleIds)`를 호출한다.
없는 ID는 결과에서 제외되며 결과 순서는 보장하지 않는다.
모든 ID가 없거나 입력 목록이 비어 있으면 빈 결과를 반환한다.

## 확인 결과

Java 25에서 다음 명령을 실행해 통과했다.

```bash
./gradlew spotlessApply spotlessCheck test --tests '*ArticleServiceTest' --tests '*ArticleContentQueryTest'
```

실제 DB 조회로 두 글의 여섯 필드와 일부 또는 전체 ID가 없을 때의 결과를 확인했다.
빈 목록이면 저장소와 매퍼를 호출하지 않는 것을 확인했다.
저장소의 DB 조회 예외가 같은 예외 객체로 전달되는 것을 확인했다.
