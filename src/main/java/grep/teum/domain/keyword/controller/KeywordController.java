package grep.teum.domain.keyword.controller;

import grep.teum.domain.keyword.controller.docs.KeywordControllerDocs;
import grep.teum.domain.keyword.dto.response.KeywordFileResponse;
import grep.teum.domain.keyword.service.KeywordService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/keywords")
public class KeywordController implements KeywordControllerDocs {

    private final KeywordService keywordService;

    @Override
    @GetMapping
    public ResponseEntity<List<KeywordFileResponse>> getKeywordFile() {
        return ResponseEntity.ok(keywordService.getKeywordFile());
    }
}
