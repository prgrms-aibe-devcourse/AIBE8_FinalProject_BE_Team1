package com.readme.domain.techfeed.controller;

import com.readme.domain.techfeed.dto.response.HnItemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * HnItemController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface HnItemControllerDocs {

    @Operation(summary = "Hacker News 인기글", description = "이번 수집의 인기 순위순(1위부터)")
    @SecurityRequirements
    ResponseEntity<List<HnItemResponse>> getTopItems();

    @Operation(summary = "Hacker News 최신글", description = "작성 시각 최신순 30개")
    @SecurityRequirements
    ResponseEntity<List<HnItemResponse>> getLatestItems();
}
