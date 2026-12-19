package com.readme.domain.blog.controller;

import com.readme.domain.blog.dto.response.TechBlogArticleResponse;
import com.readme.domain.blog.dto.response.TechBlogCompanyResponse;
import com.readme.global.response.CursorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.List;
import org.springframework.http.ResponseEntity;

public interface TechBlogControllerDocs {

    @Operation(
            summary = "기술 블로그 회사 파일 목록",
            description =
                    "기술 블로그 폴더에 보일 회사 목록을 출처 id 순서로 준다. 켜진 출처만 준다. fileName은 확장자 없는 이름이고 확장자와 대소문자는 프론트 폴더 구조 테마가 정한다")
    @SecurityRequirements
    ResponseEntity<List<TechBlogCompanyResponse>> getCompanies();

    @Operation(
            summary = "기술 블로그 회사 글 목록",
            description = "회사 파일 하나의 글을 발행 시각 최신순으로 20개씩 준다. 없는 출처나 꺼진 출처나 기술 블로그가 아닌 출처는 404를 준다")
    @SecurityRequirements
    ResponseEntity<CursorResponse<TechBlogArticleResponse>> getArticles(
            @Parameter(description = "회사 파일 목록의 sourceId") Long sourceId,
            @Parameter(description = "첫 페이지는 비운다. 다음 페이지는 응답의 nextCursor") String cursor);
}
