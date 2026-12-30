# #384 NewsData.io 검색어를 키워드 표에서 분리하고 검색한 카테고리도 저장

- 이슈: #384, 담당: 태민, 작성일: 2026-12-28, 수정일: 2026-12-29

## 한 줄 요약

NewsData.io 검색어를 `application.yml`에서 읽고, 받은 기사를 태그 규칙으로 걸린 카테고리와 검색한 카테고리에 모두 저장한다. 검색어는 실제 API로 측정한 결과에 맞춰 조정했다.

## 한 일

| 종류 | 내용 |
| --- | --- |
| 새 설정 | `teum.newsdata.title-words`: 카테고리별 제목 검색어 |
| 바뀐 것 | `NewsDataProperties`: 검색어를 읽고, ETC를 뺀 카테고리에 검색어가 없으면 서버 시작을 막는다 |
| 바뀐 것 | `NewsDataCollector`: 검색어를 키워드 표 대신 설정에서 읽고, 저장할 때 검색한 카테고리를 넘긴다 |
| 바뀐 것 | `NewsDataArticleSaver`: 이미 저장된 기사가 다시 나오면 검색한 카테고리만 추가한다 |
| 바뀐 것 | `NewsArticleService`: `createNewsDataArticle()`이 검색한 카테고리를 받고, `addCategory()`가 생겼다 |
| 새 메서드 | `ArticleService.findArticleId()`: 출처와 guid(출처가 기사마다 붙인 고유 값)로 기사 번호를 찾는다 |
| 조정한 것 | `teum.newsdata.title-words`: 측정 결과에 따라 단어 7개를 뺐다 |
| 조정한 것 | `teum.newsdata.categories`의 DEV: `technology`에서 `technology,science,business`로 넓혔다 |
| 지운 것 | `KeywordService.findCollectWords()`, `KeywordRepository.findDisplayWords()`: 쓰는 곳이 없어졌다 |

## 흐름

```
서버 시작
  → NewsDataProperties: title-words를 읽음
       ETC를 뺀 카테고리에 검색어가 없으면 NEWSDATA_CATEGORY_NOT_CONFIGURED_EXCEPTION으로 시작 실패

수집
  → NewsDataCollector.collectCategory()
       ① titleWordsOf(category)로 검색어를 읽어 요청을 만듦
       ② 받은 기사를 정제하고 거름
       ③ NewsDataArticleSaver.save(sourceId, article, category)
            새 기사        → article과 news_article 저장, 카테고리는 태그 규칙 + 검색한 카테고리
            이미 있는 기사 → 검색한 카테고리가 없을 때만 추가
```

## 핵심 메서드

### `NewsDataArticleSaver.save()`

- 하는 일: 새 기사면 저장하고 true, 이미 있으면 검색한 카테고리만 추가하고 false를 돌려준다.
- 왜: 한 기사가 여러 카테고리에 어울리면 모든 카테고리에 보여야 한다. 기사 내용은 그대로 두고 카테고리만 더한다.

```java
articleService
        .findArticleId(sourceId, article.id())
        .ifPresent(savedId -> newsArticleService.addCategory(savedId, searchedCategory));
```

### `NewsArticleService.toCategories()`

- 하는 일: 태그 규칙으로 걸린 카테고리와 검색한 카테고리를 합친다. 둘 다 없으면 ETC다.
- 왜: 검색어를 태그 규칙과 나누면, 검색에는 걸렸지만 태그 규칙에는 안 걸리는 기사가 생긴다. RSS 기사는 검색한 카테고리가 없어 빈 값을 넘기므로 분류가 전과 같다.

```java
Set<Category> categories = new HashSet<>(matchResult.categories());
categories.addAll(searchedCategories);
return categories.isEmpty() ? Set.of(Category.ETC) : categories;
```

## 검색어 측정과 조정

2026-12-29에 1차 검색어로 NewsData.io를 실제로 호출해 쟀다. 12/28 하루치 기사 기준이다.

| 카테고리 | 1차 검색어 건수 | 뺀 단어 |
| --- | ---: | --- |
| AI | 40 | 생성형 AI |
| DEV | 39 | 데이터센터, 먹통, IT업계 |
| SECURITY | 124 | 없음 |
| BIGTECH | 183 | 삼성전자 |
| STARTUP | 29 | 팁스, VC |

단어를 뺀 이유는 다음과 같다.

| 단어 | 건수 | 이유 |
| --- | ---: | --- |
| 삼성전자 | 93 | 첫 10건이 대부분 할인 행사와 주가 기사였다 |
| 데이터센터 | 15 | 대부분 부동산과 투자 기사였다 |
| 생성형 AI | 5 | 지자체와 수사 기사가 많았다 |
| 먹통 | 1 | 대학 원서접수 기사였다 |
| IT업계, 팁스, VC | 0 | 걸린 기사가 없었다 |

- "AI" 한 단어는 493건이라 검색어로 쓰지 않고, "AI 에이전트"처럼 좁은 단어를 쓴다.
- DEV 분류를 `technology,science,business`로 넓히면 39건에서 57건으로 늘었다. 데이터센터를 빼기 전 검색어로 잰 값이다.

## 다른 사람이 쓰는 법

- NewsData.io 검색어는 `application.yml`의 `teum.newsdata.title-words`만 고친다. 뉴스 태그, 테크 피드 태그, 키워드 구독에는 영향이 없다.
- 검색어는 카테고리마다 100자 이하여야 한다. 공백이 든 단어의 따옴표와 " OR "도 센다. 서버 시작 때는 검사하지 않고 `NewsDataPropertiesTest`가 검사한다.
- `ArticleService.findArticleId(sourceId, guid)`는 저장된 기사가 없으면 빈 `Optional`을 준다.

## 한계·다음 이슈

- 하루치만 쟀으므로 요일이나 이슈에 따라 건수가 달라질 수 있다.
- 조정한 뒤의 검색어로는 다시 재지 않았다. 카테고리별 건수는 배포한 뒤 수집 기록에서 확인한다.
- 이미 저장된 기사를 만나면 수집을 멈추던 문제는 #401에서 고쳤다. 이제 뒤 페이지의 기사에도 검색한 카테고리가 추가된다.
