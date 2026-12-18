package com.readme.domain.techfeed.controller;

import com.readme.domain.techfeed.dto.response.HnItemResponse;
import com.readme.domain.techfeed.service.HnItemService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/tech-feeds/hacker-news")
public class HnItemController implements HnItemControllerDocs {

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
