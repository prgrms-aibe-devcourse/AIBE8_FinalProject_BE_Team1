# teum — API 서버

> AI에게 작업을 맡기고 기다리는 잠깐의 시간 동안 자연스럽게 오늘의 개발 소식을 보며 리프레시할 수 있는 위장 서비스

**teum**은 VSCode처럼 보이는 직장인·개발자용 뉴스 웹 서비스입니다.

에디터에는 항상 진짜 같은 코드가 떠 있고, Z 키를 누르는 동안에만 뉴스가 보입니다.

화면 설명은 [프론트엔드 저장소](https://github.com/prgrms-aibe-devcourse/AIBE8_FinalProject_FE_Team1)에 있습니다.

이 저장소는 **API 서버**입니다. 뉴스·기술 블로그·테크 피드·채용공고를 모아 저장하고, 화면에 목록과 회원 기능을 제공합니다.

## 이 서버가 하는 일

| 영역 | 하는 일 | 패키지 | 담당 |
| --- | --- | --- | --- |
| 회원·인증 | 이메일 가입·로그인, JWT(Access 15분 / Refresh 14일, HttpOnly 쿠키), 구글 로그인, 탈퇴(2주 유예) | `member` | 영서 |
| 친구·차단·신고·커뮤니티·게임 | 친구 코드로 친구 추가, 회원 차단, 신고·제재, 자유게시판, 미니게임 기록 | `friend`, `block`, `report`, `community`, `game` | 영서 |
| 공통 수집 | 출처 목록에 등록한 RSS·Atom 피드를 주기마다 가져와 정제하고 중복을 거름, 수집할 때마다 실행 결과를 수집 기록으로 남김 | `collect` | 현정 |
| 기술 블로그 | 기술 블로그 9곳의 글을 회사별 목록으로 | `blog` | 현정 |
| 뉴스 | 이투데이·TechCrunch(RSS)와 NewsData.io 수집, 카테고리·태그 지정, 같은 사건 묶기, 카테고리 목록 | `news` | 태민 |
| 키워드 | 키워드 검색, 구독·해제, 구독한 기사 모아 보기 | `keyword` | 태민 |
| 테크 피드 | GeekNews(Atom)·Hacker News(공식 API) 수집과 목록 | `techfeed` | 지웅 |
| 채용공고 | 회사 채용 페이지의 공개 API(Greenhouse)로 한국 공고 수집, 직무 10개로 분류, 내려간 공고 정리 | `job` | 지웅 |

```
[스케줄러] 출처마다 주기적으로 수집 → 정제·중복 거르기 → MySQL 저장 → 목록 캐시(Redis) 지우기
[화면]     목록 요청 → Redis 캐시 → 없으면 MySQL 조회 후 캐시에 채움
[매일]     기간이 지난 글·마감 공고·3개월 지난 접속 기록 삭제
```

## 데이터 출처와 원칙

| 출처 | 방법 | 조건 |
| --- | --- | --- |
| 이투데이 | RSS | 비상업 목적만, AI 학습 금지. 수집 키워드가 걸린 기사만 보여 줌 |
| TechCrunch | RSS | 제목·요약을 고치지 않음, 출처 표시·원문 링크 |
| NewsData.io | API (무료 플랜) | 하루 두 번 수집, 하루 200크레딧. "Powered by NewsData.io API" 표시 |
| 기술 블로그 9곳 | RSS·Atom | 회사 이름·원문 링크 표시, 요청이 오면 출처를 끄고 글 삭제 |
| GeekNews | Atom | 요약 사용 허락 받음 |
| Hacker News | 공식 API | 원문·토론 링크 |
| 회사 채용 페이지 (Greenhouse) | API | 인증키 없음. 제목과 원문 링크만 보여 주고 본문은 저장하지 않음 |

- **비상업 서비스**입니다. 광고와 유료 기능이 없습니다. 넣게 되면 출처 이용 조건을 처음부터 다시 검토합니다.
- **글의 본문과 이미지는 저장하지 않습니다.** 제목, 요약, 출처, 발행 시각, 원문 링크만 저장합니다. 본문 크롤링과 iframe은 쓰지 않습니다.
- 한 출처가 실패해도 다른 출처의 수집은 계속합니다.
- 권리자가 요청하면 그 출처를 끄고 저장한 글을 지웁니다.

## 기술 스택

| 구분 | 기술 |
| --- | --- |
| 언어·프레임워크 | Java 25, Spring Boot 4.2 |
| 인증 | Spring Security, JWT (jjwt) |
| 데이터 | Spring Data JPA, MySQL 8.4 |
| 캐시·토큰 저장 | Redis 8 |
| API 문서 | springdoc (Swagger UI) |
| 검사 | JUnit, Spotless (Palantir Java Format), GitHub Actions |
| 로컬 DB | Docker Compose |
| 배포 | AWS (예정) |

## 실행

```bash
cp .env.example .env   # 처음 한 번
docker compose up -d   # MySQL·Redis 켜기 (테스트도 이 DB를 쓴다)
./gradlew bootRun      # http://localhost:8080
```

- API 문서: <http://localhost:8080/swagger-ui/index.html> (가입 → 로그인 → `accessToken`을 **Authorize**에 붙여 넣으면 로그인한 상태로 호출)
- 검사: `./gradlew build` (컴파일 + 테스트 + 코드 모양)
- 자세한 내용: [docs/BACKEND.md](docs/BACKEND.md)

## 패키지 구조

```
grep.teum
├── global/     공통 코드 — 팀장만 수정 (ErrorCode만 각자 자기 구역에 추가)
│   ├── config/      SecurityConfig, SwaggerConfig
│   ├── security/    JWT 필터·토큰, 로그인한 사용자(LoginMember)
│   ├── exception/   ErrorCode, BusinessException, GlobalExceptionHandler
│   └── entity/      BaseEntity (생성·수정 시각)
└── domain/     도메인별 코드 (엔티티 하나당 패키지 하나, DTO만 dto/, 파일이 많으면 기능별 하위 패키지)
    └── member, friend, block, report, community, game, collect, blog, news, keyword, techfeed, job
```

- 다른 도메인의 데이터는 그 도메인 Service 메서드로만 가져옵니다. (예: 회원은 `memberService.getMember()`)
- 성공 응답은 DTO를 그대로, 실패 응답은 `{ code, message, errors }`입니다.

## 개발 규칙

- 코드 작성 원칙: [docs/CLEAN_CODE.md](docs/CLEAN_CODE.md)
- Git·코드 컨벤션, 패키지별 담당: [docs/CONVENTION.md](docs/CONVENTION.md)
- 실행·Swagger·CI: [docs/BACKEND.md](docs/BACKEND.md)
- 이슈 정리: [docs/issues/](docs/issues/README.md) — PR마다 작성(docs · chore 제외), 없으면 CI 실패
- AI 작업 원칙: [CLAUDE.md](CLAUDE.md)
