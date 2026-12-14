# #147 enum을 enums 패키지로 분리

- 이슈: #147 · 담당: 영서 · 작성일: 2026-12-14

## 한 줄 요약

엔티티 필드에 쓰는 enum을 `entity` 패키지에서 `enums` 패키지로 분리했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 옮긴 것 | `MemberRole`, `SignInMethod`를 `member/entity`에서 `member/enums`로 |
| 바뀐 것 | `docs/CONVENTION.md` · 하위 패키지 표에 `enums` 추가, `entity`는 엔티티만. 예시 트리 수정 |
| 바뀐 것 | `CLAUDE.md` · 하위 패키지 목록에 `enums` 추가 |

## 다른 사람이 쓰는 법

- import 경로가 바뀌었다: `member.enums.MemberRole`, `member.enums.SignInMethod`
