package grep.teum.domain.techfeed.controller;

import grep.teum.domain.techfeed.dto.response.GeekNewsArticleResponse;
import grep.teum.global.response.CursorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

/**
 * GeekNewsController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface GeekNewsControllerDocs {

    @Operation(summary = "GeekNews 글 목록", description = "최근 7일 글을 발행 시각 최신순으로 20개씩. content는 요약. 틀린 커서는 400")
    @SecurityRequirements
    ResponseEntity<CursorResponse<GeekNewsArticleResponse>> getArticles(String cursor);
}
