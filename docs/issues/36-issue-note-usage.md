# #36 이슈 정리 README에 /issue-note 사용법 추가

- 이슈: #36 · 담당: 영서 · 작성일: 2026-12-04

## 한 줄 요약

`docs/issues/README.md`에 「사용법」을 추가했다. Claude Code로 쓸 때의 순서와, 직접 쓸 때의 방법.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 바뀐 것 | `docs/issues/README.md` — 「사용법」 (Claude Code로 쓸 때 / 직접 쓸 때) |

## 흐름

```
기능 브랜치에서 작업 끝
 → 저장소 폴더에서 Claude Code 켜고 /issue-note
 → 초안 docs/issues/<브랜치에서 type을 뺀 이름>.md
 → 읽고 고치기, 「(작성자가 채우기)」 채우기
 → 커밋해서 같은 PR에
```

## 헷갈리기 쉬운 것

- **명령어 이름은 어디에 적혀 있나**: 스킬 폴더 이름(`.claude/skills/issue-note/`)이 `/issue-note`가 된다. SKILL.md에는 명령어 사용법이 없다.
