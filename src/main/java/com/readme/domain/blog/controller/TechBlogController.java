package com.readme.domain.blog.controller;

import com.readme.domain.blog.dto.response.TechBlogArticleResponse;
import com.readme.domain.blog.dto.response.TechBlogCompanyResponse;
import com.readme.domain.blog.service.TechBlogService;
import com.readme.global.response.CursorResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/tech-blogs")
public class TechBlogController implements TechBlogControllerDocs {

    private final TechBlogService techBlogService;

    @Override
    @GetMapping
    public ResponseEntity<List<TechBlogCompanyResponse>> getCompanies() {
        return ResponseEntity.ok(techBlogService.getCompanies());
    }

    @Override
    @GetMapping("/{sourceId}/articles")
    public ResponseEntity<CursorResponse<TechBlogArticleResponse>> getArticles(
            @PathVariable Long sourceId, @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(techBlogService.getArticles(sourceId, cursor));
    }
}
