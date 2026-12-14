package com.readme.domain.keyword.controller.docs;

import com.readme.domain.keyword.dto.response.KeywordFileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface KeywordControllerDocs {

    @Operation(summary = "키워드 파일", description = "구독할 수 있는 단어를 카테고리 순서, 카테고리 안은 가나다순으로 준다")
    @SecurityRequirements
    ResponseEntity<List<KeywordFileResponse>> getKeywordFile();
}
