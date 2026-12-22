package grep.teum.domain.game.forge.controller;

import grep.teum.domain.game.forge.dto.response.ForgeAttendanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

/**
 * ForgeController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface ForgeControllerDocs {

    @Operation(summary = "천년의 대장간 규칙표", description = "무기 18종, 희귀도별 강화 확률표(천분율)·비용, 출석·결투 보상. 화면은 이 값을 하드코딩하지 않고 쓴다")
    ResponseEntity<ForgeCatalogResponse> getCatalog();

    @Operation(
            summary = "내 대장간 정보",
            description = "골드, 오늘 출석했는지, 연속 출석, 대표 무기 id, 결투 승·무·패, 오늘 남은 결투 수. " + "처음 오면 프로필과 첫 무기(+1 일반 무기)를 만든다")
    ResponseEntity<ForgeProfileResponse> getProfile(LoginMember loginMember);

    @Operation(
            summary = "출석",
            description = "하루 한 번(한국 시간 자정 기준) 200,000G. 어제도 출석했으면 연속 출석이 이어지고 7일마다 100,000G를 더 준다. "
                    + "오늘 이미 출석했으면 409 FORGE_ALREADY_ATTENDED_EXCEPTION")
    ResponseEntity<ForgeAttendanceResponse> attend(LoginMember loginMember);
}
