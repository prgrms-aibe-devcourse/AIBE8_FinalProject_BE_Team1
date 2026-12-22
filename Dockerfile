# 빌드는 밖(내 컴퓨터 또는 GitHub Actions)에서 하고, 이미지는 만들어진 jar만 실행한다
# 만들기: ./gradlew clean bootJar -x test && docker build -t teum-backend .
FROM eclipse-temurin:25-jre
# 기본 시간대가 UTC라서 LocalDateTime.now()(created_at 등)·@Scheduled cron·로그 시각을 한국 시각으로 맞춘다
ENV TZ=Asia/Seoul
WORKDIR /app
# bootJar가 함께 만드는 -plain.jar(실행 안 되는 jar)는 이 패턴에 걸리지 않는다
COPY build/libs/*-SNAPSHOT.jar app.jar
EXPOSE 8080
# 서버 메모리의 60%까지만 자바가 쓰게 해서 Redis와 OS가 쓸 몫을 남긴다
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]
