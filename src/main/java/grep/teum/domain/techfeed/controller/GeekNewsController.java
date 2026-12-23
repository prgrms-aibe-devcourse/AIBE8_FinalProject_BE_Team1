package grep.teum.domain.techfeed.controller;

import grep.teum.domain.techfeed.dto.response.GeekNewsArticleResponse;
import grep.teum.domain.techfeed.service.GeekNewsService;
import grep.teum.global.response.CursorResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/tech-feeds/geeknews")
public class GeekNewsController implements GeekNewsControllerDocs {

    private final GeekNewsService geekNewsService;

    @Override
    @GetMapping("/articles")
    public ResponseEntity<CursorResponse<GeekNewsArticleResponse>> getArticles(
            @RequestParam(required = false) String cursor) {
        return ResponseEntity.ok(geekNewsService.getArticles(cursor));
    }
}
