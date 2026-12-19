package grep.teum.domain.news.controller;

import grep.teum.domain.news.controller.docs.NewsControllerDocs;
import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.service.NewsListService;
import grep.teum.global.response.CursorResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
