package grep.teum.domain.game.forge.controller;

import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

/**
 * ForgeController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface ForgeControllerDocs {

    @Operation(summary = "천년의 대장간 규칙표", description = "무기 18종, 희귀도별 강화 확률표(천분율)·비용, 출석·결투 보상. 화면은 이 값을 하드코딩하지 않고 쓴다")
    ResponseEntity<ForgeCatalogResponse> getCatalog();
}
