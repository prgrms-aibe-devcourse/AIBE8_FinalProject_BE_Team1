# #7 백엔드 CI 추가 (빌드·테스트·코드 모양 검사)

- 이슈: #7 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

dev·main으로 가는 PR마다 GitHub Actions가 MySQL·Redis를 띄우고 `./gradlew build`(컴파일·테스트·코드 모양 검사)를 돌려, 통과(`backend check` ✅)해야 병합되게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 파일 | `.github/workflows/backend-ci.yml` — CI 작업 정의. 검사 이름 `backend check` |
| 새 파일 | `docker-compose.yml` — 로컬 MySQL 8.4(3306)·Redis 8(6379), 계정 `readme`/`readme` |
| 새 파일 | `docs/BACKEND.md` — 실행 방법, CI 검사 설명, 설정 파일 안내 |
| 바뀐 것 | `build.gradle` — Spotless 8.12.0 + Palantir Java Format 2.103.0, 기존 코드에 `spotlessApply` 적용 |
| 바뀐 것 | `CONVENTION.md` — 포맷 규칙을 Spotless 기준으로, 보드 안내를 BE 보드 자동 추가 기준으로 |
| 바뀐 것 | `task.md` — `projects:` 줄 삭제 (마크다운 템플릿은 지원하지 않음) |
| 저장소 설정 | 병합 후 dev·main 보호 규칙: PR로만, 승인 1명, `backend check` 통과 필수 |

## 흐름

```
dev·main으로 PR 올리기 / 새 커밋 push / 병합
 → GitHub Actions가 backend-ci.yml 실행 (같은 PR의 이전 검사는 취소)
      ① services: MySQL·Redis 컨테이너 켜기 → health check 통과할 때까지 대기
      ② 코드 받기 → Java 25 → Gradle 준비
      ③ ./gradlew build
           컴파일                 (문법·타입 오류면 ❌)
           테스트 contextLoads    (서버가 MySQL·Redis에 못 붙으면 ❌)
           spotlessCheck          (코드 모양이 규칙과 다르면 ❌)
 → PR 아래에 backend check ✅/❌
 → 보호 규칙: ✅ + 승인 1명이어야 병합 버튼이 열림
```

- CI(지속적 통합): 코드를 올릴 때마다 빌드·테스트를 자동으로 돌려 깨진 코드가 합쳐지지 않게 하는 것.
- GitHub Actions: GitHub이 빌려주는 서버에서 `.github/workflows/*.yml`에 적은 명령을 실행하는 기능.
- 로컬에서 미리 보기: `docker compose up -d` → `./gradlew spotlessApply` → `./gradlew build` (CI와 같은 검사)

## 핵심 설정

### `services` — CI에서 MySQL·Redis 띄우기

- 하는 일: 검사 서버 옆에 MySQL·Redis 컨테이너를 켜고, `--health-cmd`가 성공할 때까지 기다린 뒤 단계를 시작한다.
- 왜: 테스트를 H2(메모리 DB) 대신 실제 MySQL·Redis로 돌리기로 했다 (커밋). 값은 `docker-compose.yml`과 같게 맞춰 로컬과 CI가 같은 DB를 쓴다.
- H2 대신 실제 DB를 고른 이유: H2는 MySQL과 SQL 문법·동작이 달라서, 테스트는 통과했는데 실제 DB에서 실패할 수 있다.

```yaml
mysql:
  image: mysql:8.4
  env:
    MYSQL_DATABASE: readme
  options: >-
    --health-cmd="mysqladmin ping -h localhost"
```

### `./gradlew build` 한 줄

- 하는 일: 컴파일 + 테스트 + `spotlessCheck`를 한 번에 돌린다.
- 왜: 프론트 CI(`frontend check`)처럼 검사를 `backend check` 하나로 묶어, 보호 규칙에 하나만 걸면 되게 했다.

### `spotless { palantirJavaFormat('2.103.0') }`

- 하는 일: `spotlessApply`는 코드 모양을 자동으로 고치고, `spotlessCheck`는 다르면 실패시킨다.
- 왜: 코드 모양이 다른 코드가 병합되지 않게. 들여쓰기 같은 규칙을 문서 대신 도구가 정한다.
- 왜 Palantir: Google 포맷(들여쓰기 2칸)과 달리 4칸 들여쓰기이고, 람다·메서드 체이닝 줄바꿈이 읽기 좋다.

### `concurrency`

- 하는 일: 같은 PR(브랜치)에 새 커밋을 올리면 돌던 검사를 멈추고 새 커밋만 검사한다.

```yaml
concurrency:
  group: backend-ci-${{ github.ref }}
  cancel-in-progress: true
```

## 다른 사람이 쓰는 법

- 테스트 전에 Docker Desktop을 켜고 `docker compose up -d`. 안 켜면 `contextLoads`가 DB 연결 실패로 깨진다.
- 커밋 전에 `./gradlew spotlessApply`. 빼먹으면 CI가 `spotlessCheck`에서 ❌.
- ❌가 뜨면 PR의 Details에서 실패한 단계를 본다.

## 헷갈리기 쉬운 것

- **테스트가 읽는 DB 설정**: 이 PR에선 `src/test/resources/application.yml`을 따로 뒀지만, 지금은 지우고 테스트도 `application-local.yml`(기본 프로필 local)을 쓴다 (#9에서 바뀜).
- **`docker-compose.yml` 비밀번호**: 내 컴퓨터 전용 값이라 저장소에 있어도 된다. 배포 서버 값은 저장소에 넣지 않는다.
- **`services`와 `docker-compose.yml`**: 같은 MySQL·Redis를 CI는 `services`로, 로컬은 `docker compose`로 띄운다. 둘 다 `localhost:3306`·`6379`라 설정 파일 하나로 둘 다 연결된다.

## 한계·다음 이슈

- 다음: 설정 파일을 공통·local·prod로 나누기(#9)
