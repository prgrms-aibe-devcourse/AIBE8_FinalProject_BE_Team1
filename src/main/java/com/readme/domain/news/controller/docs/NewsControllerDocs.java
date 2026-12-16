package com.readme.domain.news.controller.docs;

import com.readme.domain.news.dto.response.NewsCategoryResponse;
import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.global.response.CursorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface NewsControllerDocs {

    @Operation(
            summary = "카테고리 기사 목록",
            description = "카테고리 파일 한 블록의 대표 기사를 발행 시각 최신순으로 20개씩 준다. 실시간 블록을 끝까지 부른 뒤 뉴스 블록을 부른다")
    @SecurityRequirements
    ResponseEntity<CursorResponse<NewsResponse>> getNews(
            Category category,
            Block block,
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") String cursor);

    @Operation(
            summary = "카테고리 파일 목록",
            description = "탐색기에 보일 카테고리 파일 목록을 Category 선언 순서로 준다. fileName은 확장자 없는 이름이고, 확장자와 대소문자는 프론트 폴더 구조 테마가 정한다")
    @SecurityRequirements
    ResponseEntity<List<NewsCategoryResponse>> getCategories();
}
