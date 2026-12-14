package com.readme.domain.collect.dto;

import com.readme.domain.collect.validation.CodePointSize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record ArticleSaveRequest(
        @NotNull Long sourceId,

        @NotBlank @CodePointSize(max = 500) String guid,

        @NotBlank @CodePointSize(max = 500) String title,

        @NotBlank @CodePointSize(max = 1000) String summary,

        @NotBlank @CodePointSize(max = 1000) String link,

        @NotNull LocalDateTime publishedAt) {}
