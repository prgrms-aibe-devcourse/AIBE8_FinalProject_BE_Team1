package com.readme.domain.news.controller.docs;

import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.global.response.CursorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

public interface NewsControllerDocs {

    @Operation(
            summary = "카테고리 기사 목록",
            description = "카테고리 파일 한 블록의 대표 기사를 발행 시각 최신순으로 20개씩 준다. 실시간 블록을 끝까지 부른 뒤 뉴스 블록을 부른다")
    @SecurityRequirements
    ResponseEntity<CursorResponse<NewsResponse>> getNews(
            Category category,
            Block block,
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") String cursor);
}
