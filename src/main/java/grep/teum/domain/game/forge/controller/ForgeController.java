package grep.teum.domain.game.forge.controller;

import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse;
import grep.teum.domain.game.forge.service.ForgeCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/forge")
public class ForgeController implements ForgeControllerDocs {

    private final ForgeCatalogService forgeCatalogService;

    @Override
    @GetMapping("/catalog")
    public ResponseEntity<ForgeCatalogResponse> getCatalog() {
        return ResponseEntity.ok(forgeCatalogService.getCatalog());
    }
}
