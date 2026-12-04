# #13 생성·수정 시각을 채우는 공통 엔티티 (BaseEntity)

- 이슈: #13 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

엔티티가 `BaseEntity`를 상속만 하면 `created_at`·`updated_at` 컬럼이 생기고, 저장·수정할 때 시각이 자동으로 채워진다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 클래스 | `global/entity/BaseEntity` — `createdAt`(저장할 때, 이후 안 바뀜), `updatedAt`(저장·수정할 때) |
| 테스트 | `BaseEntityTest` — 저장하면 두 시각이 채워지고, 수정하면 `updatedAt`만 바뀌는지 |
| 문서 | `CONVENTION.md` 「Backend 규칙」 생성·수정 시각 → "엔티티는 `BaseEntity`를 상속한다" |

## 흐름

```
memberRepository.save(member)   (새 엔티티)
 → JPA가 저장(persist)할 때 @PrePersist onCreate() 호출
      createdAt = updatedAt = 지금
 → INSERT

엔티티 값 변경 → 트랜잭션 끝 (변경 감지)
 → JPA가 UPDATE 직전에 @PreUpdate onUpdate() 호출
      updatedAt = 지금
 → UPDATE   (created_at은 updatable = false라 UPDATE 문에 아예 안 들어감)
```

- 변경 감지(dirty checking): 트랜잭션 안에서 엔티티 필드만 바꾸면, 끝날 때 JPA가 달라진 것을 찾아 UPDATE를 대신 보내 주는 것.

## 핵심 메서드

### `BaseEntity.onCreate()` / `onUpdate()`

- 하는 일: 저장할 때 두 시각을 같은 값으로, 수정 직전에 `updatedAt`만 채운다.
- 왜 JPA Auditing이 아니라 `@PrePersist`·`@PreUpdate`인가: CONVENTION.md에 원래 적혀 있던 방식이고, Auditing처럼 `@EnableJpaAuditing` 설정을 따로 켤 필요가 없다 (PR #14).

```java
@PrePersist
protected void onCreate() {
    LocalDateTime now = LocalDateTime.now();
    this.createdAt = now;
    this.updatedAt = now;
}
```

- `now`를 한 번만 구해서 둘에 넣으므로, 막 저장한 엔티티는 `createdAt`과 `updatedAt`이 정확히 같다.

### 필드 선언

- 하는 일: 두 컬럼 모두 `NOT NULL`, `createdAt`은 한 번 저장되면 UPDATE로 바뀌지 않는다.
- 왜: ERD 공통 규칙상 모든 테이블에 `created_at`·`updated_at`이 들어간다 (이슈 #13).

```java
@Column(nullable = false, updatable = false)
private LocalDateTime createdAt;

@Column(nullable = false)
private LocalDateTime updatedAt;
```

## 다른 사람이 쓰는 법

```java
@Entity
public class Post extends BaseEntity {
    // createdAt·updatedAt은 선언하지 않는다
}
```

- `extends BaseEntity`만 붙이면 컬럼(`created_at datetime(6) NOT NULL` 등)과 값이 자동으로 생긴다. 예시: `domain/member/Member`
- 꺼낼 때는 `post.getCreatedAt()` (`@Getter`가 붙어 있다). setter는 없다.
- 소프트 삭제 시각(`deleted_at`)은 공통이 아니다. 필요한 엔티티에 직접 둔다 (예: `Member.deletedAt`).
- `global/entity`는 팀장만 수정한다.

## 헷갈리기 쉬운 것

- **`@MappedSuperclass`**: 자기 테이블은 없고, 필드(컬럼)만 자식 엔티티 테이블에 물려주는 부모 클래스. 그래서 `BaseEntity`로 조회할 수는 없다.
- **`abstract`**: `new BaseEntity()`로 직접 만들 일이 없게 막아 둔 것.
- **`@PreUpdate`는 실제로 바뀐 게 있을 때만** 불린다. 값을 안 바꾸면 UPDATE도, `updatedAt` 변경도 없다.
- **수정 시각은 `flush()` 때 채워진다**: `flush()`(모아 둔 변경을 DB로 보내는 것) 때 `@PreUpdate`가 불린다. 테스트에서 수정 후 `updatedAt`을 보려면 `flush()`가 필요하다 (`BaseEntityTest` 참고).
- **로컬 DB의 `base_entity_test$sample_entity` 테이블**: 테스트용 엔티티 때문에 생긴다. 데이터는 테스트가 끝나면 롤백된다.
