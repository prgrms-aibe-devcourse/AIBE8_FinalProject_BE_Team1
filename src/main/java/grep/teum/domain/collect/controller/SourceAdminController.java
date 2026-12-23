package grep.teum.domain.collect.controller;

import grep.teum.domain.collect.dto.request.SourceCreateRequest;
import grep.teum.domain.collect.dto.request.SourceEnabledChangeRequest;
import grep.teum.domain.collect.dto.response.SourceCreateResponse;
import grep.teum.domain.collect.service.SourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/sources")
public class SourceAdminController implements SourceAdminControllerDocs {

    private final SourceService sourceService;

    @Override
    @PostMapping
    public ResponseEntity<SourceCreateResponse> createSource(@Valid @RequestBody SourceCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sourceService.createSource(request));
    }

    @Override
    @PatchMapping("/{sourceId}/enabled")
    public ResponseEntity<Void> changeEnabled(
            @PathVariable Long sourceId, @Valid @RequestBody SourceEnabledChangeRequest request) {
        sourceService.changeEnabled(sourceId, request.enabled());
        return ResponseEntity.noContent().build();
    }
}
