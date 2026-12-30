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

    @Operation(summary = "천년의 대장간 규칙표", description = "무기 전체, 희귀도별 강화 확률표(천분율)·비용, 출석·결투 보상. 화면은 이 값을 하드코딩하지 않고 쓴다")
    ResponseEntity<ForgeCatalogResponse> getCatalog();

    @Operation(
            summary = "내 대장간 정보",
            description = "골드, 오늘 출석했는지, 연속 출석, 대표 무기 id, 결투 승·무·패, 오늘 남은 결투 수, 계정 전투력 보너스(천분율). "
                    + "처음 오면 프로필과 첫 무기(+1 일반 무기)를 만든다")
    ResponseEntity<ForgeProfileResponse> getProfile(LoginMember loginMember);

    @Operation(
            summary = "출석",
            description = "하루 한 번(한국 시간 자정 기준) 200,000G. 어제도 출석했으면 연속 출석이 이어지고 7일마다 100,000G를 더 준다. "
                    + "오늘 이미 출석했으면 409 FORGE_ALREADY_ATTENDED_EXCEPTION")
    ResponseEntity<ForgeAttendanceResponse> attend(LoginMember loginMember);

    @Operation(
            summary = "무기고",
            description = "부서지지 않은 내 무기, 만든 순. 다음 강화 비용·확률(천분율, +20이면 null), 파는 값, 각성할 수 있는지, 대표 무기인지")
    ResponseEntity<List<ForgeWeaponResponse>> getMyWeapons(LoginMember loginMember);

    @Operation(summary = "추억의 서고", description = "부서졌거나 각성해서 무기고에서 사라진 무기, 최근 것부터")
    ResponseEntity<List<ForgeWeaponResponse>> getMemories(LoginMember loginMember);

    @Operation(
            summary = "무기 만들기",
            description = "규칙표의 forgeCost만큼 골드를 낸다. 희귀도(확률은 규칙표의 rarities.forgeChance)와 종류를 서버에서 뽑는다. "
                    + "골드가 모자라면 409 FORGE_NOT_ENOUGH_GOLD_EXCEPTION, 무기고(10자루)가 가득 차면 409 FORGE_WEAPON_LIMIT_EXCEPTION")
    ResponseEntity<ForgeWeaponResultResponse> forge(LoginMember loginMember);

    @Operation(
            summary = "강화",
            description =
                    "결과는 SUCCESS(+1)·JUMP(+2)·KEEP·DOWN(-1)·DESTROY. 비용은 결과와 상관없이 낸다. 대표 무기가 부서지면 남은 무기 중 가장 센 것이 대표 무기가 된다. 일반 무기를 종류마다 처음 +20으로 만들면 계정 전투력이 0.4% 오른다. "
                            + "내 무기고에 없는 무기면 404, +20이면 409 FORGE_WEAPON_MAX_LEVEL_EXCEPTION, 골드가 모자라면 409")
    ResponseEntity<ForgeEnhanceResponse> enhance(LoginMember loginMember, Long weaponId);

    @Operation(
            summary = "각성",
            description =
                    "+20 무기를 같은 종류의 다음 희귀도로 바꾼다 (일반 → 에픽 +10, 희귀 → 에픽 +13, 에픽 → 레전더리 +14). 원래 무기는 추억의 서고로. 잠근 무기였으면 새 무기도 잠겨 있다. "
                            + "각성할 수 없으면 409 FORGE_WEAPON_NOT_AWAKENABLE_EXCEPTION")
    ResponseEntity<ForgeWeaponResultResponse> awaken(LoginMember loginMember, Long weaponId);

    @Operation(
            summary = "무기 팔기",
            description = "단계와 상관없이, 대표 무기도 팔 수 있다. +9까지는 강화비의 절반 정도, +10부터는 단계마다 정한 값(ForgeRule)을 받는다. "
                    + "잠근 무기면 409 FORGE_WEAPON_LOCKED_EXCEPTION")
    ResponseEntity<ForgeSellResponse> sell(LoginMember loginMember, Long weaponId);

    @Operation(
            summary = "무기 잠그기",
            description = "잠근 무기는 팔 수 없다. 강화·각성은 할 수 있고, 강화하다 부서지는 것은 막지 못한다. 이미 잠겨 있어도 204. 내 무기고에 없는 무기면 404")
    ResponseEntity<Void> lock(LoginMember loginMember, Long weaponId);

    @Operation(summary = "무기 잠금 풀기", description = "이미 풀려 있어도 204. 내 무기고에 없는 무기면 404")
    ResponseEntity<Void> unlock(LoginMember loginMember, Long weaponId);

    @Operation(summary = "대표 무기 바꾸기", description = "결투와 랭킹에 쓰는 무기. 내 무기고에 없는 무기면 404")
    ResponseEntity<Void> changeRepresentative(LoginMember loginMember, Long weaponId);

    @Operation(
            summary = "무기 랭킹",
            description = "한 사람당 대표 무기 하나로, 계정 보너스를 더한 전투력 높은 순 → 그 단계에 먼저 오른 순, 한 쪽에 20명. "
                    + "대표 무기가 없는 회원과 탈퇴한 회원은 빠진다. nickname을 주면 그 글자가 들어간 회원만 전체 순위 그대로")
    ResponseEntity<ForgeRankingResponse> getRanking(
            @Parameter(description = "닉네임 검색어 (일부만 써도 된다)") String nickname,
            @Parameter(description = "쪽 번호, 0부터") @PositiveOrZero int page);

    @Operation(summary = "내 도감", description = "모은 칸(무기 종류 × 모습 5가지 중 본 것, 먼저 모은 것부터)과 전체 칸 수")
    ResponseEntity<ForgeCollectionResponse> getCollection(LoginMember loginMember);

    @Operation(
            summary = "결투 (더미)",
            description = "내 대표 무기와 같은 무기를 든 더미(전투력 94%)와 겨룬다. 나는 계정 전투력 보너스를 더한다. "
                    + "5번 치고받아 타격(전투력 × 운 0.9~1.1)의 평균이 점수고, 소수점 둘째 자리까지 비교해 같으면 무승부. "
                    + "rounds에 타격을 순서대로 준다. "
                    + "보상은 내 대표 무기 단계 기준. 하루 10번(한국 자정 기준, 친구 결투와 합쳐서), 넘으면 409 FORGE_DUEL_LIMIT_EXCEPTION. "
                    + "대표 무기가 없으면 409 FORGE_NO_REPRESENTATIVE_WEAPON_EXCEPTION")
    ResponseEntity<ForgeDuelResultResponse> duel(LoginMember loginMember);

    @Operation(
            summary = "결투 (친구)",
            description = "친구의 대표 무기와 바로 겨룬다. 상대가 접속해 있지 않아도 된다. 점수·보상·하루 횟수는 더미 결투와 같다. "
                    + "상대도 자기 무기 단계 기준으로 방어 보상을 받는다 (하루 10번까지, 넘으면 0). "
                    + "친구가 아니면 403 NOT_FRIEND_EXCEPTION, 탈퇴한 회원이면 404 MEMBER_NOT_FOUND_EXCEPTION, "
                    + "상대에게 대표 무기가 없으면 409 FORGE_OPPONENT_NO_WEAPON_EXCEPTION")
    ResponseEntity<ForgeDuelResultResponse> duelWithFriend(LoginMember loginMember, Long memberId);

    @Operation(
            summary = "내 결투 기록",
            description = "내가 신청했거나 방어한 결투, 최근 것부터 20판. 모두 내 입장으로 준다. "
                    + "더미와 겨뤘으면 dummy가 true, 친구가 신청해 내가 방어했으면 defended가 true")
    ResponseEntity<List<ForgeDuelResponse>> getMyDuels(LoginMember loginMember);
}
