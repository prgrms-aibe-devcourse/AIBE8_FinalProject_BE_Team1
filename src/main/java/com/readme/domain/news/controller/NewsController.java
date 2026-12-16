package com.readme.domain.news.controller;

import com.readme.domain.news.controller.docs.NewsControllerDocs;
import com.readme.domain.news.dto.response.NewsCategoryResponse;
import com.readme.domain.news.dto.response.NewsResponse;
import com.readme.domain.news.enums.Block;
import com.readme.domain.news.enums.Category;
import com.readme.domain.news.service.NewsListService;
import com.readme.global.response.CursorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/news")
public class NewsController implements NewsControllerDocs {

    private final NewsListService newsListService;

    @Override
    @GetMapping
    public ResponseEntity<CursorResponse<NewsResponse>> getNews(
            @RequestParam Category category, @RequestParam Block block, @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(newsListService.getNews(category, block, cursor));
    }

    @Override
    @GetMapping("/categories")
    public ResponseEntity<List<NewsCategoryResponse>> getCategories() {
        return ResponseEntity.ok(newsListService.getCategories());
    }
}
