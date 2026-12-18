# #74 RSS 위치와 도메인 하위 패키지 규칙 반영

- 이슈: #74 · 담당: 현정 · 작성일: 2026-12-07

## 한 줄 요약

외부 API · RSS 위치와 기능별 하위 패키지 규칙을 실제 구조에 맞게 팀 문서에 적고 README 소개 문구와 줄바꿈을 다듬었다.

## 한 일

| 파일                 | 고친 내용                                                        |
|----------------------|------------------------------------------------------------------|
| `README.md`          | global 목록 · 하위 패키지 규칙 · 소개 문구 · 줄바꿈              |
| `docs/CONVENTION.md` | global 목록 · collect 줄 · 하위 패키지 규칙                      |
| `CLAUDE.md`          | 외부 API · RSS 위치 · 하위 패키지 규칙 · ErrorCode 문장 · 줄바꿈 |
| `docs/CLEAN_CODE.md` | 외부 API · RSS 위치 · 줄바꿈                                     |
| `docs/BACKEND.md`    | 줄바꿈                                                           |

**global 목록**

- README와 CONVENTION의 global 패키지 구조에서 `response/`와 `external/` 줄을 지웠다.

**외부 API · RSS 위치**

- CLAUDE.md: 외부 API는 각 담당 도메인의 ApiCollector 구현에서 호출하고 호출 전에 QuotaGuard로 한도를 확인한다. RSS·Atom 피드는 domain/collect에서 읽는다.
- CLAUDE.md global 설명에서 "외부 API"를 뺐다.
- CLEAN_CODE.md 6장 첫 규칙을 같은 내용으로 바꿨다.
- CONVENTION collect 줄 끝에 "RSS·Atom 읽기"를 붙였다.

**하위 패키지 규칙**

- 도메인 패키지에 파일이 많아지면 기능별 하위 패키지로 나눌 수 있다. (예: `collect/api` · `collect/rss`)
- README · CONVENTION · CLAUDE.md 세 곳에 적었다.

## 왜 바꿨는가

**RSS 위치**

- RSS·Atom을 읽는 곳이 공통 수집 하나뿐이라 global/external이 아니라 domain/collect에 두기로 팀장님과 정했다.
- 다른 도메인도 RSS를 직접 읽게 되면 그때 global/external로 옮긴다.

**외부 API 위치 (CLAUDE.md)**

- 외부 API는 global/external이 아니라 각 담당 도메인의 ApiCollector 구현에서 부른다. (#63)
- 그래서 "외부 API는 global/external로만 호출한다"는 문장과 global 설명의 "외부 API"를 실제 구조에 맞췄다.
- 네이버 검색 API는 쓰지 않기로 해서 예시에서 뺐다.

**하위 패키지 규칙**

- collect 패키지에 파일이 16개이고 수집 서비스 · 스케줄러 · 정제 코드가 더 들어올 예정이다.
- 팀장님과 이야기해서 도메인 안에서 기능별 하위 패키지로 나눌 수 있게 했다.
- 엔티티 · enum처럼 종류별로 나누지는 않는다.

**global 목록에서 지운 두 줄 (README · CONVENTION)**

- `response/`의 CursorResponse는 태민님이 맡는 코드라서 README와 CONVENTION의 global 목록에서 뺐다. 태민님은 global을 고칠 수 없기 때문이다.
- `external/`은 RSS가 빠지고 외부 API도 각 도메인 ApiCollector에서 부르게 되면서 쓰는 코드가 없어서 뺐다. CONVENTION에서도 같은 이유로 뺐다.

**README 소개 문구**

- 원래 문구는 "회사에서는 코드를 보는 척, 사실은 오늘의 뉴스를 읽는다."였다.
- 몰래 딴짓하는 서비스로 읽히고 뉴스만 다루는 것처럼 보였다.
- AI 작업을 기다리는 짧은 시간에 개발 소식 (뉴스 · 기술 블로그 · 테크 피드 · 채용공고)을 보며 쉬는 서비스라는 의도에 맞게 바꿨다.

**줄바꿈**

- 마크다운은 빈 줄 없이 줄만 바꾸면 화면에서 한 문단으로 붙여 보여 준다.
- 그래서 문장 사이에 빈 줄을 넣거나 목록으로 바꿨다.

## 한계·다음 이슈

- collect 패키지를 실제로 `api/`와 `rss/`로 옮기는 일은 #71 (RssReader) 머지 뒤에 따로 한다.
- `global/external` 폴더와 `package-info.java`는 global 코드라 지우지 않았다. 남길지는 팀장님이 정한다.
- `global/response/CursorResponse.java` 코드는 아직 global에 있다. 태민님 도메인으로 옮기는 일은 따로 한다.
