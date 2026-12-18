# #216 이른 시각의 마이그레이션 파일이 늦게 병합되면 서버가 켜지지 않는다

- 이슈: #216 · 담당: 영서 · 작성일: 2026-12-18

## 한 줄 요약

`spring.flyway.out-of-order: true`로, 먼저 만든 마이그레이션이 나중에 병합돼도 서버가 멈추지 않고 그 파일을 실행한다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 설정 | `application.yml` — `spring.flyway.out-of-order: true` (모든 환경) |
| 바뀐 문서 | `docs/BACKEND.md` — Flyway 규칙에 한 줄 추가 |

## 무슨 문제였나

```
dev 병합 순서:   …1214_2334 → 1215_1030 → 1215_0953(늦게 병합) → …
내 로컬 DB:      1030까지 실행함
서버 시작        → Flyway: "1030보다 이른 0953이 새로 나타났다" → Validate failed → 서버 종료
```

- 파일 이름이 만든 시각이라, 여러 브랜치에서 동시에 만들면 이른 시각 파일이 늦게 병합된다.
- 실제로 `V20261215_0953__create_hn_job_posting.sql`이 `V20261215_1030__...`보다 늦게 들어왔다.
- 배포 서버(RDS)에서 생기면 배포가 실패한다.

## 흐름 (설정 뒤)

```
서버 시작
  → Flyway가 기록표(flyway_schema_history)와 파일을 비교
  → 아직 실행 안 한 파일은 번호가 이미 지난 것이어도 실행 (로그에 [out of order])
  → JPA validate → 서버 시작
```

## 왜 이렇게 했나

- 다른 방법은 "병합 직전에 파일 이름 시각을 바꾸기" 규칙이다. 사람이 잊으면 그만이라 설정으로 막았다.
- 이미 꼬인 팀원 로컬 DB도 이 설정으로 같이 풀린다. DB를 지울 필요가 없다.

## 확인한 결과

빈 MySQL(3307)에서 jar로 직접 켜서 확인했다.

| 상황 | 결과 |
| --- | --- |
| 빈 DB | 12개 적용, 서버 시작 |
| 0953 기록을 지운 DB + `out-of-order=false` (예전) | `Detected resolved migration not applied to database: 20261215.0953` → `Validate failed`, 서버 종료 |
| 같은 DB + 이번 설정 | `Migrating … "20261215.0953 - create hn job posting" [out of order]` → 1개 적용, 서버 시작 |

- 빈 MySQL로 `./gradlew build` 통과 (테스트 625개, 실패 0)
- 사용자 로컬 DB(0953이 빠져 있던 DB)에서도 `-e SPRING_FLYWAY_OUT_OF_ORDER=true`로 켜서 8개 적용, `/actuator/health` UP (#212 확인 때)

## 다른 사람이 쓰는 법

- 서버를 켜다 `Validate failed: Migrations have failed validation`이 나왔다면 dev를 받으면 된다. DB를 지우지 않아도 된다.
- 실행 순서가 파일 이름 순서와 달라질 수 있다. 아직 병합되지 않은 다른 브랜치의 테이블·칸에 기대는 SQL은 만들지 않는다.

## 한계·다음 이슈

- 이미 실행된 파일을 고친 경우(checksum 다름)는 이 설정으로 풀리지 않는다. 그 규칙("병합된 파일은 고치지 않는다")은 그대로다.
