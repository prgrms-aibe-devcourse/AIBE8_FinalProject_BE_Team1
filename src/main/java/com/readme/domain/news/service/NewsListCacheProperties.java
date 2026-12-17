package com.readme.domain.news.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "readme.news.list-cache")
public record NewsListCacheProperties(boolean enabled, Duration ttl) {}
