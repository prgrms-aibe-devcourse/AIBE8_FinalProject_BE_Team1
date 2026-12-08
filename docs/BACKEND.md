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
