package grep.teum.domain.collect.controller;

import grep.teum.domain.collect.dto.request.SourceCreateRequest;
import grep.teum.domain.collect.dto.request.SourceEnabledChangeRequest;
import grep.teum.domain.collect.dto.response.CollectLogResponse;
import grep.teum.domain.collect.dto.response.CollectStatusResponse;
import grep.teum.domain.collect.dto.response.SourceCreateResponse;
import grep.teum.domain.collect.service.CollectLogService;
import grep.teum.domain.collect.service.SourceService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/sources")
public class SourceAdminController implements SourceAdminControllerDocs {

    private final SourceService sourceService;
    private final CollectLogService collectLogService;

    @Override
    @PostMapping
    public ResponseEntity<SourceCreateResponse> createSource(@Valid @RequestBody SourceCreateRequest request) {
        SourceCreateResponse response = sourceService.createSource(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Override
    @PatchMapping("/{sourceId}/enabled")
    public ResponseEntity<Void> changeEnabled(
            @PathVariable Long sourceId, @Valid @RequestBody SourceEnabledChangeRequest request) {
        sourceService.changeEnabled(sourceId, request.enabled());
        return ResponseEntity.noContent().build();
    }

    @Override
    @GetMapping("/collect-status")
    public ResponseEntity<List<CollectStatusResponse>> getCollectStatuses() {
        List<CollectStatusResponse> responses = collectLogService.getCollectStatuses();
        return ResponseEntity.ok(responses);
    }

    @Override
    @GetMapping("/{sourceId}/collect-logs")
    public ResponseEntity<List<CollectLogResponse>> getCollectLogs(@PathVariable Long sourceId) {
        List<CollectLogResponse> responses = collectLogService.getCollectLogs(sourceId);
        return ResponseEntity.ok(responses);
    }
}
