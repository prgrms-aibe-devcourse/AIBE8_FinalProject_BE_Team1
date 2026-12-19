# #235 출처에 영문 slug 칸 추가

- 이슈: #235 · 담당: 현정 · 작성일: 2026-12-19

## 한 줄 요약

`source`에 영문 식별 이름 `slug` 칸을 더하고 기술 블로그 9곳에 값을 넣었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| Flyway | `slug` 칸과 `uk_source_slug` 유니크 키를 더하고 9곳에 값을 넣었다. |
| Source | `slug` 필드와 생성자 인자를 더했다. |
| SourceCreateRequest | `slug`를 받는다. 소문자 · 숫자 · `-`만 받는다. |
| SourceService | 기술 블로그면 slug를 꼭 받는다. 다른 출처면 slug를 막는다. |
| ErrorCode | `SOURCE_SLUG_DUPLICATED_EXCEPTION`(409)을 더했다. |
| 테스트 | `SourceAdminControllerTest`에 4개를 더했다. |

## 기술 블로그 slug

| 출처 | slug |
| --- | --- |
| 토스 | `toss` |
| 카카오 | `kakao` |
| 카카오페이 | `kakaopay` |
| LY | `lycorp` |
| 우아한형제들 | `woowahan` |
| 뱅크샐러드 | `banksalad` |
| 버즈빌 | `buzzvil` |
| 올리브영 | `oliveyoung` |
| 인프랩 | `inflab` |

LY는 `ly`가 너무 짧아서 블로그 주소에 있는 `lycorp`를 썼다.

## 흐름

```text
POST /api/admin/sources
  ├─ slug 모양이 틀림 → 400 errors.slug
  ├─ 기술 블로그인데 slug 없음 → 400 errors.slug
  ├─ 기술 블로그가 아닌데 slug 있음 → 400 errors.slug
  └─ 저장
       ├─ uk_source_slug에 걸림 → 409 SOURCE_SLUG_DUPLICATED_EXCEPTION
       └─ 성공 → 201
```

## 핵심 결정

### slug는 NULL을 허용한다

뉴스와 API 출처는 파일 이름이 필요 없다.
NOT NULL로 두면 출처를 직접 INSERT하는 다른 테스트가 깨진다.
MySQL 유니크 키는 NULL을 여러 개 허용하므로 slug 없는 출처가 여러 개여도 된다.

### 기술 블로그가 아닌 출처에는 slug를 막는다

RSS 출처에 collectorKey를 넣으면 막는 기존 규칙과 같은 방식이다.
그래서 slug가 있으면 기술 블로그라는 뜻이 유지된다.

### 중복은 DB 유니크 키 하나로만 막는다

URL · 이름 · 수집기 키는 저장 전에 `existsBy...`로 한 번 확인하고 DB 유니크 키로 한 번 더 막는다.
slug는 사전 확인을 두지 않고 DB 유니크 키에 걸린 예외만 409로 바꾼다.
이 API는 개발자만 가끔 부르므로 확인을 두 번 할 필요가 없다.
그래서 테스트도 하나로 충분하다.

## 다른 사람이 쓰는 법

- 기술 블로그 출처를 등록할 때 요청에 `"slug": "toss"`처럼 넣는다.
- `new Source(...)`는 두 번째 인자가 slug다. 기술 블로그가 아니면 `null`을 넣는다.

## 헷갈리기 쉬운 것

- `@Pattern`은 값이 `null`이면 검사하지 않는다. 그래서 slug가 없는 경우는 서비스에서 따로 막는다.
- 빈 문자열 `""`은 `@Pattern`의 `+`(한 글자 이상)에 걸려서 모양 오류가 된다.

## 한계·다음 이슈

- 기술 블로그 회사 파일 목록 API가 slug를 fileName으로 쓰는 일은 #236에서 한다.
- 출처 목록 조회 API는 아직 없어서 slug를 응답에 넣는 곳이 없다.
- 등록 뒤에 slug를 바꾸는 API는 없다. 바꿔야 하면 DB에서 고친다.

## 확인 결과

`./gradlew build`를 실행해 전체 테스트 677개가 통과했다.

| 확인 | 방법 | 결과 |
| --- | --- | --- |
| 기술 블로그에 slug 없음 | 테스트 | 400 · `errors.slug` |
| slug에 대문자 · 밑줄 | 테스트 | 400 · `errors.slug` |
| 뉴스 출처에 slug 있음 | 테스트 | 400 · `errors.slug` |
| Flyway로 넣은 `toss`와 같은 slug | 테스트 | 409 · `SOURCE_SLUG_DUPLICATED_EXCEPTION` |
| 9곳 slug와 유니크 키 | 로컬 MySQL 조회 | 9곳 값과 `uk_source_slug`가 있음 |
