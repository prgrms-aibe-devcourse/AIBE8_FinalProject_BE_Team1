# #244 서비스 이름 teum으로 패키지·설정·DB 이름 변경

- 이슈: #244 · 담당: 영서 · 작성일: 2026-12-20

## 한 줄 요약

서비스 이름이 README에서 teum으로 바뀌어, 코드 안의 `readme` 이름을 모두 `teum`으로 맞췄다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 패키지 | `com.readme` → `grep.teum` (main·test 폴더, 모든 `package`·`import` 줄, `build.gradle` group) |
| 클래스 이름 | `ReadmeApplication` → `TeumApplication`, `ReadmeApplicationTests` → `TeumApplicationTests` |
| 설정 앞부분 | `readme.*` → `teum.*` (`jwt`·`cors`·`oauth2`·`newsdata`·`news.list-cache`·`collect`) — yml, `@Value`, `@ConfigurationProperties`, `@ConditionalOnProperty`, 테스트 |
| 앱·로그 이름 | `spring.application.name: teum`, 로그 파일 `logs/teum.log` |
| DB | 로컬·CI DB와 계정 `teum` / `teum` (`docker-compose.yml`, `application-local.yml`, `backend-ci.yml`) |
| 그 밖 | Swagger 제목 `teum API`, 닉네임 금칙어 `readme`·`리드미` → `teum`, `Dockerfile` 주석, `README.md`·`CLAUDE.md`·`docs/CONVENTION.md`·`docs/BACKEND.md` |

`docs/issues/`의 옛 기록은 그때 이름(`com.readme`)으로 남겨 둔다.

## 다른 사람이 쓰는 법

- 병합 뒤 열려 있는 브랜치는 dev 위로 rebase한다. 충돌 나는 `import com.readme...`는 `import grep.teum...`으로 바꾸면 된다.
- 로컬 DB 이름이 바뀌었으므로 한 번 지우고 다시 만든다: `docker compose down -v` → `docker compose up -d`
- 새 설정을 읽을 때는 `@Value("${teum.xxx}")`처럼 `teum.`으로 시작한다.

## 헷갈리기 쉬운 것

- 테스트 가입 이메일(`test@readme.com` 등)은 가짜 주소라 그대로 뒀다.
- 운영 서버는 yml이 아니라 서버 `~/teum/.env`의 `DB_URL`을 읽는다. 운영 DB 이름을 바꾸려면 RDS에 `teum` DB를 만들고 `.env`도 같이 바꿔야 한다.
