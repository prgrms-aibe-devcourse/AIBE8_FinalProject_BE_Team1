package com.readme.domain.collect.dto;

import com.readme.domain.collect.enums.SourceDomain;

public record SourceInfo(Long id, String name, SourceDomain domain, String url) {}
