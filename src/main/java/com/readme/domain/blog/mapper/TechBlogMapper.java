package com.readme.domain.blog.mapper;

import com.readme.domain.blog.dto.response.TechBlogArticleResponse;
import com.readme.domain.collect.dto.ArticleContent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TechBlogMapper {

    @Mapping(target = "content", source = "article.summary")
    @Mapping(target = "date", source = "article.publishedAt")
    @Mapping(target = "source", source = "sourceName")
    TechBlogArticleResponse toArticleResponse(ArticleContent article, String sourceName);
}
