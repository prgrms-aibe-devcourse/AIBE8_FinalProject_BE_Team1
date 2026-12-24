# #353 공통 수집과 기술 블로그 코드 모양 통일

- 이슈: #353 · 담당: 현정 · 작성일: 2026-12-24

## 한 줄 요약

공통 수집과 기술 블로그에서 같은 일을 다른 모양으로 쓴 코드를 하나로 맞추고 불필요한 주석을 지웠다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 주석 | 클래스·enum 설명과 메서드 이름을 반복하는 주석을 지웠다. |
| TechBlogController · SourceAdminController | 서비스 결과를 변수에 담고 다음 줄에서 응답한다. |
| TechBlogMapper | `toCompanyResponses()`를 `toCompanyResponseList()`로 바꿨다. |
| CollectLogMapper | 다른 매퍼처럼 하나를 바꾸는 `toResponse()`를 추가했다. |
| ArticleService | 조회·변환·저장을 한 줄에 하나씩 나눴다. |
| SourceService | 출처를 찾는 코드와 중복 오류를 바꾸는 코드를 메서드로 나눴다. 등록 값 검사를 API와 피드와 slug로 나눴다. |
| RssCollector | 요청 만들기와 저장과 id 추가를 나눴다. `toRequest()`를 public 메서드 아래로 옮겼다. |
| RssReader | 발행 시각을 구하는 코드를 `toPublishedAt()`으로 나눴다. |
| SummaryCleaner | 자를 길이를 변수에 먼저 담는다. |
| CollectService | 여러 줄인 `if`에 중괄호를 넣고 수집기 찾기와 실행을 나눴다. |
| QuotaGuard | Lua 스크립트가 돌려주는 1과 2에 상수 이름을 붙였다. |
| CollectScheduler | 출처 조회와 시각 확인과 수집 맡기기를 나누고 `submitCollect()`를 추가했다. `isMissed()`에서 마지막 기록 조회와 시각 비교를 나눴다. |
| SourceAdminControllerDocs | 출처 등록 설명에 slug 규칙과 409 오류를 더했다. |

API 주소와 요청과 응답과 수집 동작은 바꾸지 않았다.

## 핵심 메서드

### `SourceService.getSource()`

- 하는 일: id로 출처를 찾고 없으면 `SOURCE_NOT_FOUND_EXCEPTION`을 던진다.
- 왜: `findSource()`와 `changeEnabled()`에 같은 코드가 두 번 있었다.

### `SourceService.toDuplicatedException()`

- 하는 일: 저장할 때 난 DB 오류를 어느 칸이 중복인지 알려 주는 예외로 바꾼다. 중복 오류가 아니면 받은 예외를 그대로 돌려준다.
- 왜: `createSource()`에서 등록 순서만 보이게 하려고 나눴다.

```java
} catch (DataIntegrityViolationException e) {
    throw toDuplicatedException(e);
}
```

## 남긴 주석

- 코드만 보고 이유를 알 수 없는 주석은 남겼다.
- 예: API 출처만 쓰는 칸, Lua 스크립트를 하나로 묶은 이유, 중복 검사 뒤 다른 수집이 같은 글을 먼저 저장한 경우

## 확인 결과

- `./gradlew spotlessApply build`가 통과했다.
- 테스트 코드는 고치지 않았고 기존 테스트가 모두 통과했다.

## 한계·다음 이슈

- `ArticleService.existsByLink()`는 지금 쓰는 곳이 없지만 나중에 쓸 수 있어서 남겼다.
- 겹치는 테스트는 #354에서 정리한다.
