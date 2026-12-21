package grep.teum.domain.news.controller;

import grep.teum.domain.news.controller.docs.NewsControllerDocs;
import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.service.NewsListService;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class NewsController implements NewsControllerDocs {

    private final NewsListService newsListService;

    @Override
    @GetMapping("/public/news")
    public ResponseEntity<CursorResponse<NewsResponse>> getNews(
            @RequestParam Category category, @RequestParam Block block, @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(newsListService.getNews(category, block, cursor));
    }

    @Override
    @GetMapping("/public/news/categories")
    public ResponseEntity<List<NewsCategoryResponse>> getCategories() {
        return ResponseEntity.ok(newsListService.getCategories());
    }

    @Override
    @GetMapping("/news/subscriptions")
    public ResponseEntity<CursorResponse<NewsResponse>> getSubscribedNews(
            @AuthenticationPrincipal LoginMember loginMember, @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(newsListService.getSubscribedNews(loginMember.memberId(), cursor));
    }
}
