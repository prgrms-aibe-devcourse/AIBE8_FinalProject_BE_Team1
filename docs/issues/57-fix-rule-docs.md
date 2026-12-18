# #57 팀 규칙 문서의 잘못된 부분 고치기

- 이슈: #57 · 담당: 영서 · 작성일: 2026-12-07

## 한 줄 요약

프론트 저장소에서 복사해 온 규칙 문서에 남아 있던 다른 언어·다른 프로젝트 내용을 지우고, enum 저장 규칙과 `@Setter` 규칙을 이 프로젝트 기준으로 고쳤다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 문서 | `CONVENTION.md` 「Backend 규칙」 enum 저장 — 이유를 "ERD는 VARCHAR인데 DB에는 MySQL ENUM 타입으로 만들어진다"로 바꾸고, 길이는 `varchar(20)` 고정 대신 ERD를 따른다 |
| 문서 | `CONVENTION.md` 「하지 말 것」 enum `ORDINAL` 항목의 대신 할 것도 `varchar(길이)`로 |
| 문서 | `CLEAN_CODE.md` — TypeScript(`T \| undefined`)·JavaScript(`async/await`, `.then()`) 내용 삭제 |
| 문서 | `CLEAN_CODE.md` 「외부 코드와의 경계」 — 결제·S3 예시를 `global/external`(네이버 검색, RSS)로 |
| 문서 | `CLEAN_CODE.md` 「객체와 데이터」 — 「팀 결정 필요」(다른 프로젝트의 `@Setter` 허용)를 지우고 `@Setter`를 쓰지 않는다고 확정 |
| 문서 | `CLEAN_CODE.md` — 쇼핑몰(Order·Product·토스 결제) 예시를 회원 코드(`createMember`, `isLocked`, 로그인 잠금)로 |

## 왜 enum 규칙을 고쳤나

- ERDCloud를 보면 enum으로 만들 컬럼이 21개이고, 모두 VARCHAR로 설계돼 있다.
- `@Enumerated(EnumType.STRING)`만 붙이면 Hibernate가 MySQL `ENUM` 타입으로 만들어 ERD와 달라진다. 자세한 확인 과정은 #21.
- 원래 이유("값을 추가하면 저장이 실패한다")는 값이 늘어날 일이 없어 보이는 enum에서 "안 붙여도 되나?"라는 질문을 낳았다. ERD와 같게 만든다는 이유가 바로 이해된다.
- ERD에는 `varchar(20)`이 아닌 컬럼이 있다: `report.reason`·`member_setting.theme`은 VARCHAR(30), `game_record.result`는 VARCHAR(10).

## 왜 `@Setter`를 쓰지 않나

- 의미 없이 필드를 열어 두면 어디서든 값을 바꿀 수 있어서, 함께 바뀌어야 하는 값이나 지켜야 할 규칙이 빠진다.
- 값을 바꾸는 이유가 이름에 드러나는 메서드를 엔티티에 만들고 규칙은 그 안에 둔다. 예: `member.recordLoginFailure(now)`는 실패 횟수를 올리고, 5번째부터 잠금 시각을 정한다.
- 지금 코드에는 `@Setter`가 없어서 이미 이렇게 쓰고 있었다. 문서만 확정했다.

## 다른 사람이 쓰는 법

```java
@Enumerated(EnumType.STRING)
@Column(columnDefinition = "varchar(30)", nullable = false)  // 길이는 ERD에 적힌 대로
private ReportReason reason;
```

## 한계·다음 이슈

- 동작이 바뀌는 코드는 없다.
- `CLEAN_CODE.md` 메서드 이름 표는 수정을 `update`(`updateNickname`)로 적었지만, 실제 코드는 `changeNickname`, `changePassword`다. 어느 쪽으로 맞출지 팀에서 정해야 해서 이번에는 고치지 않았다.
- 🔧(자동으로 막는다) 표시 규칙 중 실제로 CI가 검사하는 건 Spotless(포맷)뿐이다.
