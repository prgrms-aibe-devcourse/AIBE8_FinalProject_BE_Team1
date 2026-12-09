package com.readme.domain.news.dto;

import java.util.List;

public record NewsDataResponse(String status, Integer totalResults, List<NewsDataArticle> results, String nextPage) {}
