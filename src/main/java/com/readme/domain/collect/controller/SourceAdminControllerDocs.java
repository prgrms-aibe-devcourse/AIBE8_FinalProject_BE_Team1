package com.readme.domain.collect.controller;

import com.readme.domain.collect.dto.request.SourceCreateRequest;
import com.readme.domain.collect.dto.response.SourceCreateResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface SourceAdminControllerDocs {

    @Operation(
            summary = "출처 등록",
            description = "새 출처를 사용 중 상태로 저장하고 201과 새 출처 id를 준다. ADMIN만 쓸 수 있고 다른 회원은 403 FORBIDDEN_EXCEPTION. "
                    + "빈 칸이나 길이 초과는 400 INVALID_INPUT_EXCEPTION")
    ResponseEntity<SourceCreateResponse> createSource(SourceCreateRequest request);
}
