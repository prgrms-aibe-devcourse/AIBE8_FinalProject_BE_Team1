package grep.teum.domain.game.forge.controller;

import grep.teum.domain.game.forge.dto.response.ForgeAttendanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse;
import grep.teum.domain.game.forge.dto.response.ForgeCollectionResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResultResponse;
import grep.teum.domain.game.forge.dto.response.ForgeEnhanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.dto.response.ForgeRankingResponse;
import grep.teum.domain.game.forge.dto.response.ForgeSellResponse;
import grep.teum.domain.game.forge.dto.response.ForgeWeaponResponse;
import grep.teum.domain.game.forge.dto.response.ForgeWeaponResultResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * ForgeController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 *
 * <p>매개변수 검증(@PositiveOrZero 등)도 여기에 둔다. 구현 메서드가 제약을 다시 붙이면 Bean Validation이 거부한다.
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

    @Operation(
            summary = "무기고",
            description = "부서지지 않은 내 무기, 전투력 높은 순. 다음 강화 비용·확률(천분율, +20이면 null), 파는 값, 각성할 수 있는지, 대표 무기인지")
    ResponseEntity<List<ForgeWeaponResponse>> getMyWeapons(LoginMember loginMember);

    @Operation(summary = "추억의 서고", description = "부서졌거나 각성해서 무기고에서 사라진 무기, 최근 것부터")
    ResponseEntity<List<ForgeWeaponResponse>> getMemories(LoginMember loginMember);

    @Operation(
            summary = "무기 만들기",
            description = "500G. 희귀도(일반 85%·희귀 14%·에픽 1%)와 종류를 서버에서 뽑는다. "
                    + "골드가 모자라면 409 FORGE_NOT_ENOUGH_GOLD_EXCEPTION, 무기고(20자루)가 가득 차면 409 FORGE_WEAPON_LIMIT_EXCEPTION")
    ResponseEntity<ForgeWeaponResultResponse> forge(LoginMember loginMember);

    @Operation(
            summary = "강화",
            description = "결과는 SUCCESS(+1)·KEEP·DOWN(-1)·DESTROY. 비용은 결과와 상관없이 낸다. 대표 무기가 부서지면 대표 무기가 없어진다. "
                    + "내 무기고에 없는 무기면 404, +20이면 409 FORGE_WEAPON_MAX_LEVEL_EXCEPTION, 골드가 모자라면 409")
    ResponseEntity<ForgeEnhanceResponse> enhance(LoginMember loginMember, Long weaponId);

    @Operation(
            summary = "각성",
            description = "+20 일반·희귀 무기를 같은 종류의 에픽(일반 → +10, 희귀 → +13)으로 바꾼다. 원래 무기는 추억의 서고로. "
                    + "각성할 수 없으면 409 FORGE_WEAPON_NOT_AWAKENABLE_EXCEPTION")
    ResponseEntity<ForgeWeaponResultResponse> awaken(LoginMember loginMember, Long weaponId);

    @Operation(
            summary = "무기 팔기",
            description = "강화비의 절반 정도를 받는다. 대표 무기는 팔 수 없다 (409 FORGE_REPRESENTATIVE_WEAPON_SELL_EXCEPTION)")
    ResponseEntity<ForgeSellResponse> sell(LoginMember loginMember, Long weaponId);

    @Operation(summary = "대표 무기 바꾸기", description = "결투와 랭킹에 쓰는 무기. 내 무기고에 없는 무기면 404")
    ResponseEntity<Void> changeRepresentative(LoginMember loginMember, Long weaponId);

    @Operation(
            summary = "무기 랭킹",
            description = "한 사람당 대표 무기 하나로, 전투력 높은 순 → 그 단계에 먼저 오른 순, 한 쪽에 20명. "
                    + "대표 무기가 없는 회원과 탈퇴한 회원은 빠진다. nickname을 주면 그 글자가 들어간 회원만 전체 순위 그대로")
    ResponseEntity<ForgeRankingResponse> getRanking(
            @Parameter(description = "닉네임 검색어 (일부만 써도 된다)") String nickname,
            @Parameter(description = "쪽 번호, 0부터") @PositiveOrZero int page);

    @Operation(summary = "내 도감", description = "모은 칸(무기 종류 × 모습 4가지 중 본 것, 먼저 모은 것부터)과 전체 칸 수")
    ResponseEntity<ForgeCollectionResponse> getCollection(LoginMember loginMember);

    @Operation(
            summary = "결투 (더미)",
            description = "친구 기능이 생기기 전까지는 내 대표 무기와 같은 전투력의 더미와 겨룬다. "
                    + "점수 = 전투력 × 운(0.95~1.05), 소수점 둘째 자리까지 비교해 같으면 무승부. "
                    + "보상은 내 대표 무기 단계 기준. 하루 10번(한국 자정 기준), 넘으면 409 FORGE_DUEL_LIMIT_EXCEPTION. "
                    + "대표 무기가 없으면 409 FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION")
    ResponseEntity<ForgeDuelResultResponse> duel(LoginMember loginMember);

    @Operation(summary = "내 결투 기록", description = "내가 신청한 결투, 최근 것부터 20판. 더미와 겨뤘으면 dummy가 true")
    ResponseEntity<List<ForgeDuelResponse>> getMyDuels(LoginMember loginMember);
}
