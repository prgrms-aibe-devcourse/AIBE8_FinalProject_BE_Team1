# #3 스프링 프로젝트 뼈대와 도메인 패키지 추가

- 이슈: #3 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

Spring Boot 4.2 + Java 25 프로젝트(`com.readme`)를 올리고, 팀원이 바로 시작할 수 있게 `global/` 6개·`domain/` 12개 패키지를 만들었다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 파일 | `build.gradle`, `settings.gradle`, Gradle wrapper(`gradlew`) — 빌드 설정 |
| 새 클래스 | `ReadmeApplication` — 서버 시작점 |
| 새 클래스 | `ReadmeApplicationTests` — 서버가 뜨는지만 보는 기본 테스트 (`contextLoads`) |
| 새 패키지 | `global/`: config, security, exception, response, entity, external — 팀장만 수정 |
| 새 패키지 | `domain/`: member·friend·report·community·game(영서), collect·blog(현정), news·keyword(태민), collectlog·techfeed·job(지웅) |
| 바뀐 것 | `.gitignore`에 `.DS_Store`, `.gitattributes`로 `gradlew` 줄바꿈 LF 고정 |

## 흐름

서버가 켜지는 순서:

```
./gradlew bootRun
 → ReadmeApplication.main()
 → @SpringBootApplication: com.readme 아래 모든 패키지에서 @Controller·@Service 등을 찾아 등록
 → 설정 파일 읽기 (application.yml, 기본 프로필 local)   (#9에서 바뀜, 처음엔 application.properties)
 → MySQL·Redis 연결 → http://localhost:8080
```

팀원이 기능을 만들 때:

```
담당 패키지 찾기 (package-info.java 또는 CONVENTION.md 「패키지 구조」)
 → src/main/java/com/readme/domain/<패키지>/ 에 엔티티·Controller·Service·Repository
 → DTO만 dto/ 하위 패키지
```

## 핵심 파일

### `package-info.java` (패키지마다 1개, 18개)

- 하는 일: 패키지 설명 주석에 담당자와 엔티티를 적는다.
- 왜: 빈 폴더는 Git에 올라가지 않는다. 파일 하나를 넣어 패키지를 남기면서, 누가 무엇을 만드는지 코드 옆에서 바로 보이게 했다.

```java
/**
 * 회원 (영서) — Member, MemberSetting, AccessLog
 */
package com.readme.domain.member;
```

### `build.gradle`

- 하는 일: Java 25, Spring Boot 4.2.0. 의존성은 Web MVC, JPA, Redis, Security, OAuth2 Client, Validation, Lombok, MySQL.
- 왜 이 버전: 프로젝트를 시작할 때의 최신 LTS(오래 지원하는 버전) Java와 최신 안정 버전 Spring Boot.
- 이후 추가: Spotless(#7), springdoc·Swagger(#17), jjwt·JWT(#23)

```gradle
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}
```

### `ReadmeApplication`

- 하는 일: `main()`에서 스프링을 시작한다. 루트 패키지 `com.readme`에 둬야 아래 `global/`·`domain/`이 모두 스캔된다.

## 헷갈리기 쉬운 것

- **toolchain**: 내 컴퓨터에 깔린 Java가 아니라 여기 적은 버전(25)으로 컴파일하라는 뜻. 팀원마다 Java 버전이 달라도 같은 결과가 나온다.
- **Gradle wrapper (`gradlew`)**: Gradle을 따로 깔지 않아도 저장소에 적힌 버전을 내려받아 실행한다. 그래서 `gradle` 대신 `./gradlew`를 쓴다.
- **컴포넌트 스캔**: `@SpringBootApplication`이 붙은 클래스의 패키지와 그 아래만 찾는다. `com.readme` 밖에 만든 클래스는 등록되지 않는다.

## 한계·다음 이슈

- 이 PR에선 `./gradlew compileJava`만 확인했다. `contextLoads`는 MySQL·Redis 연결이 필요해 실패했고, #7에서 DB를 띄워 통과시켰다.
- 다음: 백엔드 CI(#7) → 설정 파일 나누기(#9)
