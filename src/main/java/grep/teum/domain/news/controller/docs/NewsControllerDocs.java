package grep.teum.domain.news.controller.docs;

import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.dto.response.NewsSubscribedBlockResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface NewsControllerDocs {

    @Operation(
            summary = "카테고리 기사 목록",
            description = "카테고리 파일 한 블록의 대표 기사를 발행 시각 최신순으로 20개씩 준다. 실시간 블록을 끝까지 부른 뒤 뉴스 블록을 부른다")
    @SecurityRequirements
    ResponseEntity<CursorResponse<NewsResponse>> getNews(
            Category category,
            Block block,
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") String cursor);

    @Operation(
            summary = "카테고리 파일 목록",
            description = "탐색기에 보일 카테고리 파일 목록을 Category 선언 순서로 준다. fileName은 확장자 없는 이름이고, 확장자와 대소문자는 프론트 폴더 구조 테마가 정한다")
    @SecurityRequirements
    ResponseEntity<List<NewsCategoryResponse>> getCategories();

    @Operation(
            summary = "구독한 키워드가 붙은 기사 목록",
            description = "로그인 필요. 대표 기사만, 실시간과 뉴스 블록 구분 없이 발행 시각 최신순(같으면 id) 20개씩 준다."
                    + " 실시간 기준선과 카테고리 조건 없음. 키워드 여러 개에 걸린 기사는 한 번만. 구독이 없으면 빈 목록. 캐시 없음."
                    + " 비로그인은 401, 커서를 해석할 수 없으면 400")
    ResponseEntity<CursorResponse<NewsResponse>> getSubscribedNews(
            LoginMember loginMember, @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") String cursor);

    @Operation(
            summary = "구독한 키워드별 기사 블록",
            description = "로그인 필요. 구독한 키워드마다 블록 하나를 내 구독 목록 순서로 준다."
                    + " 블록에는 키워드 id와 단어, 그 키워드가 붙은 대표 기사 전체 수(totalCount), 발행 시각 최신순 대표 기사 5개가 들어간다."
                    + " totalCount는 키워드별 기사 목록을 끝까지 받았을 때의 기사 수와 같다."
                    + " 한 기사가 구독한 키워드 둘에 걸리면 두 블록에 다 보인다. 구독이 없으면 빈 배열. 캐시 없음. 비로그인은 401")
    ResponseEntity<List<NewsSubscribedBlockResponse>> getSubscribedBlocks(LoginMember loginMember);

    @Operation(
            summary = "구독한 키워드 하나의 기사 목록",
            description =
                    "로그인 필요. 구독한 키워드 하나가 붙은 대표 기사 전체를 발행 시각 최신순(같으면 id) 20개씩 준다."
                            + " 블록 API의 기사 5개도 첫 페이지에 다시 들어 있다."
                            + " 커서를 해석할 수 없으면 400 NEWS_INVALID_CURSOR_EXCEPTION, 구독하지 않은 키워드면 404 SUBSCRIPTION_NOT_FOUND_EXCEPTION, 비로그인은 401")
    ResponseEntity<CursorResponse<NewsResponse>> getKeywordNews(
            LoginMember loginMember,
            @Parameter(description = "구독한 키워드 id (블록 API의 keywordId)") Long keywordId,
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") String cursor);
}
