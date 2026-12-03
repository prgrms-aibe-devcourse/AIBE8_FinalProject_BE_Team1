# 백엔드 구조

뉴스 서비스 README의 API 서버다 (Spring Boot 4.2, Java 25). 공통 코드(`global/`)는 팀장이 만들고,
각 도메인 담당자는 자기 기능을 `domain/<패키지>/`에 만든다. 패키지별 담당은 [CONVENTION.md](CONVENTION.md) 「패키지 구조」.

## 실행

```bash
cp .env.example .env   # 처음 한 번 (외부 API 키를 넣는 파일, Git에 올라가지 않음)
docker compose up -d   # MySQL·Redis 켜기 (처음엔 이미지를 내려받느라 조금 걸린다)
./gradlew bootRun      # http://localhost:8080
docker compose down    # 다 쓰고 끄기 (데이터는 남는다)
```

## 검사 (CI)

dev·main에 PR을 올리면 GitHub Actions(`.github/workflows/backend-ci.yml`)가 `./gradlew build`를 실행한다.
PR 아래에 ✅(`backend check`)가 떠야 병합한다. ❌면 Details에서 실패한 단계를 보고 고친다.

| 단계 | 도구 | 무엇을 검사하나 |
| --- | --- | --- |
| 컴파일 | Gradle | 코드가 Java 문법·타입에 맞는지 |
| 테스트 | JUnit | 테스트가 통과하는지. CI가 MySQL·Redis를 잠깐 띄워 실제 DB로 돌린다 |
| 코드 모양 | Spotless (Palantir Java Format) | 들여쓰기·줄바꿈·import 정리가 팀 규칙과 같은지 |

CI 결과를 기다리지 않고 미리 확인하려면:

```bash
docker compose up -d     # 테스트가 MySQL·Redis에 연결한다
./gradlew spotlessApply  # 코드 모양 자동 정리 (커밋 전에)
./gradlew build          # CI와 같은 검사
```

## 설정 파일

| 파일 | 용도 |
| --- | --- |
| `application.yml` | 모든 환경 공통. 프로필을 지정하지 않으면 `local`로 실행 |
| `application-local.yml` | 내 컴퓨터·테스트·CI. `docker-compose.yml`의 MySQL·Redis에 연결 |
| `application-prod.yml` | 배포 서버. 값은 서버 환경변수(`DB_URL` 등)로 넣는다 |
| `.env` / `.env.example` | 외부 API 키 같은 비밀 값. `.env`는 Git에 올리지 않고, 키 이름만 `.env.example`에 적는다 |
| `docker-compose.yml` | 로컬 MySQL(3306)·Redis(6379). 계정은 `readme` / `readme` (내 컴퓨터 전용) |
