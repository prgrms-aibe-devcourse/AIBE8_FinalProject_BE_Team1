package grep.teum.domain.collect.dto;

import grep.teum.domain.collect.enums.SourceDomain;

public record SourceInfo(Long id, String name, String slug, SourceDomain domain, String url) {}
