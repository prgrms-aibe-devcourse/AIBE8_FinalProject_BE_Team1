package com.readme.domain.collect.controller;

import com.readme.domain.collect.dto.request.SourceCreateRequest;
import com.readme.domain.collect.dto.response.SourceCreateResponse;
import com.readme.domain.collect.service.SourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/sources")
public class SourceAdminController implements SourceAdminControllerDocs {

    private final SourceService sourceService;

    @Override
    @PostMapping
    public ResponseEntity<SourceCreateResponse> createSource(@Valid @RequestBody SourceCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sourceService.createSource(request));
    }
}
