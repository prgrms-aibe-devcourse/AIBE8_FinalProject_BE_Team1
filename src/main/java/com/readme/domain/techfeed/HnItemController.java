package com.readme.domain.techfeed;

import com.readme.domain.techfeed.dto.HnItemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/hn-items")
public class HnItemController {

    private final HnItemService hnItemService;

    @Operation(summary = "Hacker News 인기글", description = "이번 수집의 인기 순위순(1위부터)")
    @SecurityRequirements
    @GetMapping("/top")
    public ResponseEntity<List<HnItemResponse>> getTopItems() {
        return ResponseEntity.ok(hnItemService.getTopItems());
    }

    @Operation(summary = "Hacker News 최신글", description = "작성 시각 최신순 30개")
    @SecurityRequirements
    @GetMapping("/latest")
    public ResponseEntity<List<HnItemResponse>> getLatestItems() {
        return ResponseEntity.ok(hnItemService.getLatestItems());
    }
}
