# #212 배포용 Dockerfile 추가

- 이슈: #212 · 담당: 영서 · 작성일: 2026-12-18

## 한 줄 요약

밖에서 만든 jar를 Java 25 실행 이미지에 담아, 배포 서버에서 `docker run` 한 줄로 백엔드를 켤 수 있게 했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 파일 | `Dockerfile` — `eclipse-temurin:25-jre`에 `build/libs/*-SNAPSHOT.jar`를 `app.jar`로 담아 실행 |
| 새 파일 | `.dockerignore` — `.env` `.git` `.gradle` `.idea` `logs` `src`를 빌드 재료에서 뺀다 |

## 흐름

```
./gradlew clean bootJar -x test      → build/libs/AIBE8_FinalProject_BE_Team1-0.0.1-SNAPSHOT.jar
docker build -t readme-backend .     → Dockerfile대로 이미지 생성
docker run --env-file .env ...       → 비밀 값은 실행할 때 넣는다 (이미지에는 없다)
```

## 왜 이렇게 했나

- 빌드는 밖(내 컴퓨터, 나중엔 GitHub Actions)에서 한다. 메모리 2GB 서버에서 Gradle 빌드를 하면 느리고 서버가 멈출 수 있다.
- `-jre` 이미지: 실행만 하므로 컴파일러(JDK)가 없는 가벼운 이미지를 쓴다.
- `-XX:MaxRAMPercentage=60`: 자바가 컨테이너 메모리의 60%까지만 쓴다. 같은 서버의 Redis·OS 몫을 남긴다.
- `.dockerignore`의 `.env`: 지금은 jar만 COPY해서 `.env`가 들어갈 일이 없지만, 나중에 `COPY . .`로 바뀌어도 비밀 값이 이미지에 들어가지 않게 막는다.

## 확인한 결과

- `bootJar` 결과 `build/libs`에 실행 jar 하나만 생긴다 (`-plain.jar` 없음).
- 이미지 안 `/app`에는 `app.jar`만 있고, 이미지 전체와 jar 안에 `.env`가 없다.
- 로컬 MySQL·Redis(docker compose)에 붙여 `prod` 프로필로 켰다. `Started ReadmeApplication`, `GET /actuator/health` → `{"status":"UP"}`.

```bash
docker run -d --name readme-backend-test -p 8081:8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e DB_URL=jdbc:mysql://host.docker.internal:3306/readme -e DB_USERNAME=readme -e DB_PASSWORD=readme \
  -e REDIS_HOST=host.docker.internal \
  -e JWT_SECRET=local-test-jwt-secret-key-must-be-at-least-32-bytes \
  -e CORS_ALLOWED_ORIGINS=http://localhost:5173 \
  -e OAUTH2_REDIRECT_URI=http://localhost:5173/oauth2/callback \
  readme-backend
```

## 헷갈리기 쉬운 것

- 컨테이너 안에서 `localhost`는 컨테이너 자신이다. 내 컴퓨터의 MySQL은 `host.docker.internal`로 부른다.
- `EXPOSE 8080`은 메모일 뿐이다. 실제로 포트를 여는 건 `docker run -p 8081:8080`(내 컴퓨터 8081 → 컨테이너 8080)이다.
- 서버가 켜지는 데 20초쯤 걸린다. 그 전에 부르면 `Connection reset by peer`가 난다.

## 한계·다음 이슈

- 로컬 DB에 이른 시각 마이그레이션이 늦게 들어와서 처음 실행 때 Flyway 검사에서 멈췄다. `-e SPRING_FLYWAY_OUT_OF_ORDER=true`로 확인했고, 설정 반영은 #216.
- 이미지를 서버로 옮기고 자동으로 배포하는 일(GitHub Actions)은 다음 이슈.
