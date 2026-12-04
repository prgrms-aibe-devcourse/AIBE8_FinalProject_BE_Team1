# #9 실행 환경별 설정 파일 나누기 (application.yml)

- 이슈: #9 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

설정을 공통(`application.yml`)·내 컴퓨터(`local`)·배포 서버(`prod`)로 나누고, 아무 옵션 없이 `./gradlew bootRun`만 해도 docker-compose의 MySQL·Redis에 연결되게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 파일 | `application.yml` — 모든 환경 공통. 기본 프로필 `local`, `.env` 읽기, `open-in-view: false` |
| 새 파일 | `application-local.yml` — `localhost:3306` MySQL·`localhost:6379` Redis (계정 `readme`/`readme`), `ddl-auto: update` |
| 새 파일 | `application-prod.yml` — DB·Redis 값을 서버 환경변수(`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `REDIS_HOST`, `REDIS_PORT`)로 받음, `ddl-auto: validate` |
| 새 파일 | `.env.example` — 비밀 값 키 이름만 적는 견본. `.env`는 `.gitignore`에 추가 |
| 지운 것 | `application.properties`, `src/test/resources/application.yml` (테스트도 local 설정을 씀) |
| 문서 | `BACKEND.md` 설정 파일 표, `CONVENTION.md` 보호 규칙 체크박스 `[x]` |

- 이후 이슈에서 yml에 추가된 값: `readme.cors.*`(#11), `springdoc.*`(#17, prod에서 Swagger 끄기), `readme.jwt.*`·`JWT_SECRET`(#23)

## 흐름

```
./gradlew bootRun (또는 테스트·CI 실행)
 → 프로필 결정: SPRING_PROFILES_ACTIVE가 있으면 그 값, 없으면 spring.profiles.default = local
 → ① application.yml 읽기            (공통 값)
 → ② .env 읽기                       (없으면 건너뜀. optional:)
 → ③ application-{프로필}.yml 읽기     (같은 키가 있으면 ①을 덮어씀)
 → ${DB_URL} 같은 자리 채우기          (환경변수·.env에서 찾음. prod에서 값이 없으면 서버가 뜨지 않음)
 → DB·Redis 연결 → Tomcat 8080 시작
```

- 프로필(profile): "지금 어느 환경에서 도는지"를 나타내는 이름. `local`이면 `application-local.yml`을 함께 읽는다.

## 핵심 설정

### `spring.profiles.default: local`

- 하는 일: 프로필을 지정하지 않으면 `local`로 실행한다. 배포 서버만 `SPRING_PROFILES_ACTIVE=prod`를 준다.
- 왜: 팀원이 옵션 없이 `bootRun`·테스트를 돌려도 바로 로컬 DB에 붙게 하려고 (이슈 완료 조건).

### `spring.config.import: optional:file:.env[.properties]`

- 하는 일: 프로젝트 폴더의 `.env`를 설정 파일처럼 읽는다. `JWT_SECRET=...`이 `${JWT_SECRET}` 자리에 들어간다.
- 왜: API 키 같은 비밀 값을 저장소에 올리지 않기 위해. `.env`는 Git에서 빠지고 키 이름만 `.env.example`에 남는다.

```yaml
spring:
  profiles:
    default: local
  config:
    import: optional:file:.env[.properties]
```

### 테스트 전용 `application.yml` 삭제

- 하는 일: 테스트도 `local` 프로필로 돌아 `application-local.yml`의 MySQL·Redis를 쓴다. CI도 같은 주소의 서비스를 띄운다.
- 왜: 값이 local과 같아서 중복이었다 (PR #10).

### `spring.jpa.open-in-view: false`

- 하는 일: 응답을 다 쓸 때까지 DB 연결을 붙잡아 두는 기능을 끈다. 지연 로딩은 서비스(트랜잭션) 안에서만 된다.
- 왜: 켜 두면 응답이 끝날 때까지 DB 연결을 잡고 있어 연결이 모자랄 수 있다. 끄면 DB 조회를 서비스 안에서 끝내도록 강제된다.

## 다른 사람이 쓰는 법

- 처음 한 번: `cp .env.example .env` → `docker compose up -d` → `./gradlew bootRun`
- 외부 API 키가 필요하면 `.env`에 값을 넣고, **키 이름만** `.env.example`에 한 줄 추가해서 PR에 올린다.
- 값을 yml에서 쓸 때: `${키이름}` (기본값을 주려면 `${키이름:기본값}`). 배포 서버용 값은 서버 환경변수로 넣는다.
- 환경마다 다른 값은 `application-local.yml` / `application-prod.yml`에, 모두 같은 값은 `application.yml`에 둔다.

## 헷갈리기 쉬운 것

- **`.env[.properties]`의 대괄호**: `.env`는 확장자가 없어서 "properties 형식(`키=값`)으로 읽어라"라고 알려 주는 것.
- **우선순위**: OS 환경변수가 `.env`·yml보다 세다. 서버에 같은 이름의 환경변수가 있으면 그 값이 쓰인다.
- **`ddl-auto`**: `update`(local)는 엔티티를 보고 테이블을 고치고, `validate`(prod)는 엔티티와 테이블이 맞는지 확인만 하고 다르면 서버가 뜨지 않는다.

## 한계·다음 이슈

- 이 PR 시점에는 Security 기본 설정이 모든 요청을 401로 막았다 → #11 SecurityConfig에서 처리
