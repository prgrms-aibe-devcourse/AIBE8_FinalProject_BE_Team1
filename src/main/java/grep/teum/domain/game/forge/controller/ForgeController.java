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
import grep.teum.domain.game.forge.service.ForgeCatalogService;
import grep.teum.domain.game.forge.service.ForgeDiscoveryService;
import grep.teum.domain.game.forge.service.ForgeDuelService;
import grep.teum.domain.game.forge.service.ForgeProfileService;
import grep.teum.domain.game.forge.service.ForgeRankingService;
import grep.teum.domain.game.forge.service.ForgeWeaponService;
import grep.teum.global.security.LoginMember;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/forge")
public class ForgeController implements ForgeControllerDocs {

    private final ForgeCatalogService forgeCatalogService;
    private final ForgeProfileService forgeProfileService;
    private final ForgeWeaponService forgeWeaponService;
    private final ForgeRankingService forgeRankingService;
    private final ForgeDiscoveryService forgeDiscoveryService;
    private final ForgeDuelService forgeDuelService;

    @Override
    @GetMapping("/catalog")
    public ResponseEntity<ForgeCatalogResponse> getCatalog() {
        return ResponseEntity.ok(forgeCatalogService.getCatalog());
    }

    @Override
    @GetMapping("/me")
    public ResponseEntity<ForgeProfileResponse> getProfile(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeProfileService.getProfile(loginMember.memberId()));
    }

    @Override
    @PostMapping("/attendance")
    public ResponseEntity<ForgeAttendanceResponse> attend(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeProfileService.attend(loginMember.memberId()));
    }

    @Override
    @GetMapping("/weapons")
    public ResponseEntity<List<ForgeWeaponResponse>> getMyWeapons(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeWeaponService.getMyWeapons(loginMember.memberId()));
    }

    @Override
    @GetMapping("/memories")
    public ResponseEntity<List<ForgeWeaponResponse>> getMemories(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeWeaponService.getMemories(loginMember.memberId()));
    }

    @Override
    @PostMapping("/weapons")
    public ResponseEntity<ForgeWeaponResultResponse> forge(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeWeaponService.forge(loginMember.memberId()));
    }

    @Override
    @PostMapping("/weapons/{weaponId}/enhance")
    public ResponseEntity<ForgeEnhanceResponse> enhance(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long weaponId) {
        return ResponseEntity.ok(forgeWeaponService.enhance(loginMember.memberId(), weaponId));
    }

    @Override
    @PostMapping("/weapons/{weaponId}/awaken")
    public ResponseEntity<ForgeWeaponResultResponse> awaken(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long weaponId) {
        return ResponseEntity.ok(forgeWeaponService.awaken(loginMember.memberId(), weaponId));
    }

    @Override
    @PostMapping("/weapons/{weaponId}/sell")
    public ResponseEntity<ForgeSellResponse> sell(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long weaponId) {
        return ResponseEntity.ok(forgeWeaponService.sell(loginMember.memberId(), weaponId));
    }

    @Override
    @PutMapping("/weapons/{weaponId}/lock")
    public ResponseEntity<Void> lock(@AuthenticationPrincipal LoginMember loginMember, @PathVariable Long weaponId) {
        forgeWeaponService.lock(loginMember.memberId(), weaponId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @DeleteMapping("/weapons/{weaponId}/lock")
    public ResponseEntity<Void> unlock(@AuthenticationPrincipal LoginMember loginMember, @PathVariable Long weaponId) {
        forgeWeaponService.unlock(loginMember.memberId(), weaponId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @PutMapping("/weapons/{weaponId}/representative")
    public ResponseEntity<Void> changeRepresentative(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long weaponId) {
        forgeWeaponService.changeRepresentative(loginMember.memberId(), weaponId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @GetMapping("/ranking")
    public ResponseEntity<ForgeRankingResponse> getRanking(
            @RequestParam(required = false) String nickname, @RequestParam(defaultValue = "0") int page) {
        return ResponseEntity.ok(forgeRankingService.getRanking(nickname, page));
    }

    @Override
    @GetMapping("/collection")
    public ResponseEntity<ForgeCollectionResponse> getCollection(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeDiscoveryService.getCollection(loginMember.memberId()));
    }

    @Override
    @PostMapping("/duels")
    public ResponseEntity<ForgeDuelResultResponse> duel(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeDuelService.duelWithDummy(loginMember.memberId()));
    }

    @Override
    @PostMapping("/duels/friends/{memberId}")
    public ResponseEntity<ForgeDuelResultResponse> duelWithFriend(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId) {
        return ResponseEntity.ok(forgeDuelService.duelWithFriend(loginMember.memberId(), memberId));
    }

    @Override
    @GetMapping("/duels")
    public ResponseEntity<List<ForgeDuelResponse>> getMyDuels(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(forgeDuelService.getMyDuels(loginMember.memberId()));
    }
}
