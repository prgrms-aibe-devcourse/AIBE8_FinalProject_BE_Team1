package grep.teum.domain.news.controller;

import grep.teum.domain.news.dto.response.NewsCategoryResponse;
import grep.teum.domain.news.dto.response.NewsDataCollectDetailResponse;
import grep.teum.domain.news.dto.response.NewsResponse;
import grep.teum.domain.news.dto.response.NewsSubscribedBlockResponse;
import grep.teum.domain.news.enums.Block;
import grep.teum.domain.news.enums.Category;
import grep.teum.domain.news.service.NewsListService;
import grep.teum.domain.news.service.newsdata.NewsDataCollectDetailService;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class NewsController implements NewsControllerDocs {

    private final NewsListService newsListService;
    private final NewsDataCollectDetailService newsDataCollectDetailService;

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
    @GetMapping("/news/subscriptions/blocks")
    public ResponseEntity<List<NewsSubscribedBlockResponse>> getSubscribedBlocks(
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(newsListService.getSubscribedBlocks(loginMember.memberId()));
    }

    @Override
    @GetMapping("/news/subscriptions/{keywordId}/articles")
    public ResponseEntity<CursorResponse<NewsResponse>> getKeywordNews(
            @AuthenticationPrincipal LoginMember loginMember,
            @PathVariable Long keywordId,
            @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(newsListService.getKeywordNews(loginMember.memberId(), keywordId, cursor));
    }

    @Override
    @GetMapping("/admin/news/collect-details")
    public ResponseEntity<List<NewsDataCollectDetailResponse>> getCollectDetails() {
        List<NewsDataCollectDetailResponse> responses = newsDataCollectDetailService.getRecentDetails();
        return ResponseEntity.ok(responses);
    }
}
