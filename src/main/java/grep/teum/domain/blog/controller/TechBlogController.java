package grep.teum.domain.blog.controller;

import grep.teum.domain.blog.dto.response.TechBlogArticleResponse;
import grep.teum.domain.blog.dto.response.TechBlogCompanyResponse;
import grep.teum.domain.blog.service.TechBlogService;
import grep.teum.global.response.CursorResponse;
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
        List<TechBlogCompanyResponse> responses = techBlogService.getCompanies();
        return ResponseEntity.ok(responses);
    }

    @Override
    @GetMapping("/{sourceId}/articles")
    public ResponseEntity<CursorResponse<TechBlogArticleResponse>> getArticles(
            @PathVariable Long sourceId, @RequestParam(required = false) String cursor) {
        CursorResponse<TechBlogArticleResponse> response = techBlogService.getArticles(sourceId, cursor);
        return ResponseEntity.ok(response);
    }
}
