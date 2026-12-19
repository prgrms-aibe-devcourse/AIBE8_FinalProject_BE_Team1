package com.readme.domain.collect.dto;

import com.readme.domain.collect.enums.SourceDomain;

public record SourceInfo(Long id, String name, String slug, SourceDomain domain, String url) {}
