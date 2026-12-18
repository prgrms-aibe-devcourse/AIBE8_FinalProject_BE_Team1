# #132 sourceId로 출처 정보 읽기

- 이슈: #132 · 담당: 현정 · 작성일: 2026-12-14

## 한 줄 요약

다른 도메인에서 `sourceId`로 출처의 ID와 도메인 종류와 URL을 조회할 수 있다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| SourceService | 읽기 전용 트랜잭션에서 출처 한 건을 조회한다. |
| SourceInfo | 조회 결과를 전달하는 객체(DTO)로 `id`, `domain`, `url`을 담는다. |
| SourceMapper | `Source` 엔티티를 `SourceInfo`로 변환한다. |
| SourceServiceTest | 활성·비활성 출처의 반환값과 출처가 없을 때의 예외 코드를 검증한다. |

## 흐름

```text
다른 도메인 → SourceService.findSource(sourceId)
             → SourceRepository.findById(sourceId)
                ├─ 출처 있음 → SourceMapper.toInfo(source) → SourceInfo 반환
                ├─ 출처 없음 → BusinessException(SOURCE_NOT_FOUND_EXCEPTION) 발생
                └─ DB 조회 실패 → 조회 예외를 호출자에게 전파
```

## 핵심 메서드

### SourceService.findSource()

다른 도메인은 collect의 저장소에 직접 접근하지 않고 이 메서드로 출처를 조회한다.
기존 단건 조회 방식에 맞춰 출처가 없으면 예외를 던진다.

```java
return sourceRepository
        .findById(sourceId)
        .map(sourceMapper::toInfo)
        .orElseThrow(() -> new BusinessException(ErrorCode.SOURCE_NOT_FOUND_EXCEPTION));
```

### SourceMapper.toInfo()

조회와 변환을 분리하고 `ArticleMapper`와 변환 방식을 맞췄다.
MapStruct는 컴파일할 때 이름이 같은 필드를 연결하는 변환 코드를 생성한다.

```java
@Mapper(componentModel = "spring")
public interface SourceMapper {
    SourceInfo toInfo(Source source);
}
```

## 다른 사람이 쓰는 법

호출하는 서비스에 `SourceService`를 주입한다. 출처 종류가 필요하면 다음처럼 읽는다.

```java
SourceInfo source = sourceService.findSource(sourceId);
SourceDomain domain = source.domain();
```

비활성 출처도 조회된다. 조회 성공만으로 수집이 활성화됐는지는 알 수 없다.

## 헷갈리기 쉬운 것

`findById()`는 값이 없을 수도 있는 `Optional<Source>`를 반환한다.
`findSource()`가 빈 값 처리를 맡으므로 호출자는 `SourceInfo`를 바로 사용한다.

## 한계·다음 이슈

글 내용은 조회하지 않는다. 글 ID 목록으로 내용을 조회하는 기능은 #141에서 다룬다.
