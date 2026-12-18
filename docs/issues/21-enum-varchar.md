# #21 enum 컬럼은 varchar(20)으로 만들기

- 이슈: #21 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

enum 필드에 `@Column(columnDefinition = "varchar(20)")`를 함께 붙이도록 CONVENTION.md 규칙을 고쳤다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 문서 | `CONVENTION.md` 「Backend 규칙」 enum 저장 — `@Enumerated(EnumType.STRING)` + `@Column(columnDefinition = "varchar(20)")`, 이유 한 줄 |
| 문서 | `CONVENTION.md` 「하지 말 것」 enum `ORDINAL` 항목의 대신 할 것도 같게 |

## 흐름

회원가입(#20)에서 `Member.role`로 직접 만들어 보고 `SHOW CREATE TABLE member`로 확인한 결과:

```
@Enumerated(STRING)만                → role enum('ADMIN','USER')
 + @JdbcTypeCode(SqlTypes.VARCHAR)   → role varchar(20) + CHECK (role in ('USER','ADMIN'))
 + @Column(columnDefinition = "varchar(20)") → role varchar(20) NOT NULL 만   ← 채택
```

```
앞의 두 방법으로 만든 뒤 enum에 값 추가
 → 로컬 ddl-auto: update는 컬럼 타입·CHECK 제약을 고치지 않음
 → 새 값 저장 시 실패
```

- `ddl-auto: update`(엔티티를 보고 테이블을 알아서 만들거나 컬럼을 추가해 주는 설정. 있는 컬럼 타입은 안 바꾼다): local만 쓰고, prod는 `validate`다.
- Hibernate 설정 `hibernate.type.prefer_native_enum_types: false`는 MySQL에서 효과가 없었다.

## 다른 사람이 쓰는 법

```java
@Enumerated(EnumType.STRING)
@Column(columnDefinition = "varchar(20)", nullable = false)
private MemberRole role;
```

- enum 필드를 만들 때 두 어노테이션을 같이 붙인다. ERD 공통 규칙 "Enum은 문자열로 저장"과도 맞다.

## 헷갈리기 쉬운 것

- **`STRING`이어도 문자열 컬럼이 아니다**: `EnumType.STRING`은 "이름으로 저장"한다는 뜻일 뿐, 컬럼 타입은 Hibernate 7이 MySQL `ENUM`으로 고른다.
