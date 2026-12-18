# 백엔드 구조

뉴스 서비스 README의 API 서버다 (Spring Boot 4.2, Java 25).

공통 코드(`global/`)는 팀장이 만들고, 각 도메인 담당자는 자기 기능을 `domain/<패키지>/`에 만든다.

패키지별 담당은 [CONVENTION.md](CONVENTION.md) 「패키지 구조」.

## 실행

```bash
cp .env.example .env   # 처음 한 번 (외부 API 키를 넣는 파일, Git에 올라가지 않음)
docker compose up -d   # MySQL·Redis 켜기 (처음엔 이미지를 내려받느라 조금 걸린다)
./gradlew bootRun      # http://localhost:8080
docker compose down    # 다 쓰고 끄기 (데이터는 남는다)
```

## DB 테이블 바꾸기 (Flyway)

테이블은 엔티티가 아니라 `src/main/resources/db/migration/`의 SQL 파일이 만든다 (#131). Git이 코드 변경을 커밋으로 남기듯, 테이블 변경을 SQL 파일로 하나씩 남긴다.

- 서버(테스트 포함)가 켜질 때 Flyway가 DB의 기록표(`flyway_schema_history`)를 보고 **아직 실행하지 않은 파일만** 버전 순서대로 실행한다. 따로 실행할 명령은 없다.
- 그다음 JPA(`ddl-auto: validate`)가 엔티티와 테이블이 맞는지 확인만 한다. 엔티티에 새 칸·테이블을 만들고 SQL 파일을 안 만들면 서버·테스트가 `Schema validation: missing column ...`으로 뜨지 않는다. CI도 빈 DB에서 같은 검사를 해서 PR에서 걸린다.

엔티티에 필드·테이블을 추가하거나 바꿀 때:

```
1. 엔티티를 고친다
2. db/migration/에 새 파일을 만든다     V20261215_1430__add_member_bio.sql
3. 바꿀 SQL만 적는다                   ALTER TABLE member ADD COLUMN bio varchar(100);
4. ./gradlew build로 확인 → 엔티티와 SQL을 같은 PR에 올린다
```

- 파일 이름: `V<날짜>_<시각>__<할 일>.sql`. 날짜·시각은 파일을 만든 때(`yyyyMMdd_HHmm`), 할 일은 영어 소문자와 `_`. 밑줄은 버전 뒤에 **두 개**(`__`)다.
- 순서 번호(V2, V3) 대신 날짜를 쓰는 이유: 두 사람이 동시에 파일을 만들어도 번호가 겹치지 않는다.
- 이른 시각 파일이 나중에 병합돼도 된다 (`spring.flyway.out-of-order: true`, #216). 더 늦은 파일까지 실행한 DB에서도 빠진 파일만 골라 실행한다. 대신 실행 순서가 파일 이름 순서와 달라질 수 있으니, 아직 병합되지 않은 다른 브랜치의 테이블·칸에 기대는 SQL은 만들지 않는다.
- **dev에 병합된 파일은 고치지 않는다.** 이미 실행된 파일이 바뀌면 Flyway가 기록과 다르다며 서버를 띄우지 않는다. 고칠 게 있으면 새 파일을 추가한다.
- 처음 테이블 전체는 `V20261211_1615__init.sql`에 있다.

Flyway를 넣기 전(`ddl-auto: update`)에 만든 로컬 DB는 한 번 지우고 다시 만든다. 지우지 않으면 서버가 ``Found non-empty schema(s) `readme` but no schema history table.``(기록표 없이 테이블만 있는 DB)로 뜨지 않는다.

```bash
docker compose down -v   # -v: MySQL 데이터까지 지운다
docker compose up -d     # 빈 DB로 다시 켜기 → 서버를 켜면 Flyway가 테이블을 만든다
```

## API 문서 (Swagger)

서버를 켜고 <http://localhost:8080/swagger-ui/index.html>을 연다. 컨트롤러를 만들면 문서가 자동으로 생기고, 화면에서 바로 요청을 보내 볼 수 있다.

배포 서버(prod)에서는 문서를 끈다.

- 모든 API에는 기본으로 자물쇠(JWT 토큰 필요)가 붙는다. 오른쪽 위 **Authorize**에 Access Token을 넣으면 로그인한 상태로 호출된다.
- 로그인이 필요한 API 시험하기: `POST /api/public/auth/signup`으로 가입 → `POST /api/public/auth/login` 응답의 `accessToken` 복사 → **Authorize**에 붙여 넣기 (15분 동안 유효)
- 컨트롤러에서 로그인한 사용자는 `@AuthenticationPrincipal LoginMember loginMember`로 받는다. `loginMember.memberId()`가 회원 ID다.
- Swagger 어노테이션(`@Operation`, `@SecurityRequirements`)은 컨트롤러에 붙이지 않고 `~ControllerDocs` 인터페이스에 붙인다. 이름은 컨트롤러 이름 뒤에 `Docs`를 붙인다 (`NewsController` → `NewsControllerDocs`, `~Api`처럼 다른 이름은 쓰지 않는다). 컨트롤러는 그 인터페이스를 `implements`하고 요청 처리 코드만 둔다. 매핑(`@GetMapping`)과 검증(`@Valid`), 파라미터 어노테이션(`@RequestBody`, `@AuthenticationPrincipal`)은 컨트롤러에 남긴다.
- 로그인 없이 쓰는 API(`/api/public/**`)는 Docs 인터페이스 메서드에 `@SecurityRequirements`를 붙여 자물쇠를 뺀다. 실제 허용 여부는 `SecurityConfig`가 정한다.

```java
// NewsControllerDocs.java — 문서만
public interface NewsControllerDocs {

    @Operation(summary = "뉴스 목록")
    @SecurityRequirements
    ResponseEntity<List<NewsResponse>> getNews();
}

// NewsController.java — 요청 처리만
@RestController
public class NewsController implements NewsControllerDocs {

    @Override
    @GetMapping("/api/public/news")
    public ResponseEntity<List<NewsResponse>> getNews() { ... }
}
```

## 서버 상태·로그 보기 (Actuator)

서버 안의 상태(살아 있는지, 요청 수·응답 시간, 로그)를 주소로 볼 수 있다 (#135). 배포 후 확인과 부하 테스트·운영 중 로그 확인에 쓴다.

| 주소 | 보여 주는 것 | 볼 수 있는 사람 |
| --- | --- | --- |
| `/actuator/health` | 서버·DB·Redis가 살아 있는지 (`UP` / `DOWN`) | 누구나 |
| `/actuator/metrics` | 측정 항목 목록. `/actuator/metrics/http.server.requests`처럼 이름을 붙이면 그 값 (요청 수·응답 시간 등) | 관리자 |
| `/actuator/loggers` | 패키지별 로그 단계 (INFO·DEBUG). 서버를 끄지 않고 바꿀 수 있다 | 관리자 |
| `/actuator/logfile` | 로그 파일 내용 | 관리자 |

- 웹에 여는 주소는 `application.yml`의 `management.endpoints.web.exposure.include`에 적은 4개뿐이다. 여기 없는 주소(`env` 등)는 관리자도 404다. 비밀 값이 보이는 `env`·`heapdump`는 열지 않는다.
- 누가 볼 수 있는지는 `SecurityConfig`가 정한다. `/actuator/health`만 `permitAll`, 나머지 `/actuator/**`는 `hasRole("ADMIN")`이다. 로그인 없이 요청하면 401, 일반 회원은 403.
- 관리자로 보기: 관리자 회원으로 로그인해 받은 Access Token을 헤더에 넣는다. 아직 관리자 계정을 만드는 기능이 없어서, 로컬에서는 DB에서 회원의 `role`을 `ADMIN`으로 바꾸고 다시 로그인한다.

```bash
curl localhost:8080/actuator/health
curl -H "Authorization: Bearer <관리자 accessToken>" localhost:8080/actuator/metrics/http.server.requests
```

**로그 파일**

- 콘솔 로그가 `logs/readme.log`에도 쌓인다 (`logging.file.name`). `logs/`는 `.gitignore`에 있어 커밋되지 않는다.
- 파일이 10MB를 넘거나 날짜가 바뀌면 새 파일로 나뉘고, **14일**이 지난 파일은 지워진다 (`logging.logback.rollingpolicy.max-history`). 부하 테스트(12/28~) 로그를 발표(1/11)까지 남기려고 2주로 정했다.
- 배포 서버의 로그 파일 위치는 AWS 배포 때 정한다.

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
| `db/migration/*.sql` | 테이블을 만들고 바꾸는 SQL. 서버가 켜질 때 Flyway가 실행한다 |
| `docker-compose.yml` | 로컬 MySQL(3306)·Redis(6379). 계정은 `readme` / `readme` (내 컴퓨터 전용) |
