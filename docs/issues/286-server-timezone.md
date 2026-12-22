# #286 배포 서버 시간대를 Asia/Seoul로 맞추기

- 이슈: #286 · 담당: 영서 · 작성일: 2026-12-22

## 한 줄 요약

백엔드 이미지의 시간대를 `Asia/Seoul`로 정해서, 시간대를 따로 정하지 않은 시각(`created_at` 등)이 한국 시각으로 저장된다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `Dockerfile`: `ENV TZ=Asia/Seoul` 한 줄 추가 |

## 흐름

```
main 병합 → backend-deploy.yml이 Dockerfile을 서버로 복사 → docker build
 → 컨테이너 환경변수 TZ=Asia/Seoul
 → JVM이 TZ를 읽어 기본 시간대(ZoneId.systemDefault())를 Asia/Seoul로 정함
      ① LocalDateTime.now() (BaseEntity의 createdAt·updatedAt, 로그인 잠금, 탈퇴 복구 기한) → 한국 시각
      ② @Scheduled(cron = "0 0 4 * * *") 정리 스케줄러 3개 → 한국 시각 새벽 4시에 실행 (전에는 오후 1시)
      ③ 로그 시각 → +09:00
```

## 핵심 내용

### `Dockerfile`의 `ENV TZ=Asia/Seoul`

- 하는 일: 컨테이너와 JVM의 기본 시간대를 한국 시각으로 정한다.
- 왜: `eclipse-temurin:25-jre` 이미지는 기본 시간대가 UTC다. 서버 `.env`에 넣는 방법도 있지만, 저장소에 남아야 리뷰할 수 있고 서버를 새로 만들어도 빠지지 않는다. `-Duser.timezone`은 JVM만 바꾸고, `TZ`는 컨테이너 안 `date`까지 같이 맞춘다.

```dockerfile
FROM eclipse-temurin:25-jre
ENV TZ=Asia/Seoul
```

### 확인한 결과 (로컬, 같은 jar로 이미지 두 개를 만들어 비교)

| | 바꾸기 전 | 바꾼 뒤 |
| --- | --- | --- |
| 컨테이너 `date` | `06:37:04 AM UTC` | `03:37:04 PM KST` |
| 시작 로그 | `2026-12-22T06:37:22.782Z` | `2026-12-22T15:37:28.869+09:00` |
| 회원가입 후 `member.created_at` | `2026-12-22 06:37:23` | `2026-12-22 15:37:30` |

## 헷갈리기 쉬운 것

- 뉴스·수집 쪽(`CollectService`, `QuotaGuard`, `RssReader`, `NewsDataFetchWindow` 등)은 `ZoneId.of("Asia/Seoul")`을 직접 넣어서 원래 한국 시각이었다. 이번 변경으로 바뀌지 않는다.
- 오목의 `Instant.now()`(시간대 없는 순간)는 시간대와 상관없다.
- MySQL `DATETIME` 컬럼은 받은 `LocalDateTime`을 그대로 저장한다. DB 시간대는 바꾸지 않아도 된다.

## 한계·다음 이슈

- 바꾸기 전에 저장된 시각은 UTC 그대로다. 그래서 배포 시점 앞뒤로 9시간 차이가 난다.
  - 잠겨 있던 계정은 배포하자마자 잠금이 풀린다.
  - 탈퇴 회원의 복구 기한(2주)이 9시간 일찍 끝난다.
  - 예전 글의 작성 시각은 화면에 9시간 늦게 보인다.
- 예전 데이터는 보정하지 않는다. 시간이 지나 옛 행이 정리되거나 오래된 글이 되면 차이가 눈에 띄지 않는다. Flyway로 보정하면 원래 KST로 저장된 팀원 로컬 DB까지 9시간이 더해진다.
- 배포 서버 컨테이너에서 `docker exec teum-backend date`로 KST가 나오는지는 배포 뒤에 확인한다.
