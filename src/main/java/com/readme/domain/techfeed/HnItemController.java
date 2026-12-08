package com.readme.domain.techfeed;

import com.readme.domain.techfeed.dto.HnItemResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/hn-items")
public class HnItemController implements HnItemApi {

    private final HnItemService hnItemService;

    @Override
    @GetMapping("/top")
    public ResponseEntity<List<HnItemResponse>> getTopItems() {
        return ResponseEntity.ok(hnItemService.getTopItems());
    }

    @Override
    @GetMapping("/latest")
    public ResponseEntity<List<HnItemResponse>> getLatestItems() {
        return ResponseEntity.ok(hnItemService.getLatestItems());
    }
}
