package grep.teum.domain.game.forge.controller;

import grep.teum.domain.game.forge.dto.response.ForgeAttendanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.service.ForgeCatalogService;
import grep.teum.domain.game.forge.service.ForgeProfileService;
import grep.teum.global.security.LoginMember;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/forge")
public class ForgeController implements ForgeControllerDocs {

    private final ForgeCatalogService forgeCatalogService;
    private final ForgeProfileService forgeProfileService;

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
}
