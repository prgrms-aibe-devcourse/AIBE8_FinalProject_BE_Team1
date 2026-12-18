# 작업 원칙

- 이 저장소의 코드는 다음 작업의 본보기가 된다.
- 기존 코드의 패턴을 따르되, 따르려는 패턴이 우회 코드나 중복으로 보이면 복제하지 말고 먼저 알린다.
- 코드 작성 원칙은 docs/CLEAN_CODE.md, 컨벤션은 docs/CONVENTION.md를 따른다.

## 서비스 컨셉

- VSCode처럼 **보이기만** 하는 뉴스 서비스(README)의 API 서버다. 화면은 프론트 저장소(AIBE8_FinalProject_FE_Team1)에 있다.
- 외부 API는 각 담당 도메인의 ApiCollector 구현에서 호출하고 호출 전에 QuotaGuard로 한도를 확인한다. RSS·Atom 피드는 domain/collect에서 읽는다.

## 문제를 고칠 때

- 증상을 덮지 말고 근본 원인을 고친다. sleep, 재시도, 예외 무시, 경고 억제로 넘어가고 싶으면 멈추고 원인을 설명한다.
- 빌드·포맷·테스트가 실패하면 규칙을 끄거나 테스트를 약하게 만들지 않는다.
- 옳은 일을 하지 않은 이유를 주석에 적지 않는다.
- 새로 만들기 전에 기존 메서드·ErrorCode·공통 클래스가 있는지 먼저 찾는다.

## 작업을 끝냈다고 말하기 전에

- 빌드와 검사를 실행하고 결과를 보여준다.
- 동작이 바뀌었으면 실제로 실행한 증거(요청과 응답, 로그)를 남긴다.
- 확인하지 못한 부분은 그대로 밝힌다.

## PR을 올리기 전에

- issue-note 스킬로 docs/issues/<이슈번호>-<기능명>.md를 작성해 같은 PR에 넣는다. docs · chore 브랜치는 작성하지 않는다.
- 확인한 완료 조건만 이슈 체크박스에 체크한다.

## 같은 지적을 다시 받았을 때

- 이 문서에 문장을 추가하기보다 Spotless·Checkstyle·ArchUnit 규칙이나 테스트로 자동 차단할 방법을 먼저 제안한다.

## 명령어

- docker compose up -d (MySQL·Redis, 테스트 전에 필요)
- ./gradlew build / ./gradlew test / ./gradlew spotlessApply / ./gradlew bootRun

## 구조

- 패키지 루트: com.readme
    - domain/{도메인}: 엔티티 하나당 패키지 하나. 안은 종류별 하위 패키지 controller · service · repository · entity · enums · mapper · scheduler · validation · dto(request · response, 그 외 결과값은 dto 바로 아래). 없는 종류는 만들지 않는다. 자세한 기준은 docs/CONVENTION.md 「패키지 구조」
    - global/: 공통 (예외, 보안, 설정) — 팀장만 수정. 단, ErrorCode는 도메인 담당자가 각자 자기 도메인 구역에 추가한다
    - 테이블은 Flyway가 만든다. 엔티티를 바꾸면 src/main/resources/db/migration/V<yyyyMMdd_HHmm>__<할 일>.sql을 추가한다. dev에 병합된 SQL 파일은 고치지 않고, ddl-auto(validate)도 바꾸지 않는다
    - 다른 도메인 데이터는 그 도메인 Service 메서드로만 조회
    - Swagger 어노테이션(@Operation, @SecurityRequirements)은 컨트롤러가 아니라 controller 패키지의 ~ControllerDocs 인터페이스에 (이름은 컨트롤러 이름 + Docs, ~Api X). 컨트롤러는 implements만
