package com.readme.domain.collect.mapper;

import com.readme.domain.collect.dto.request.ArticleSaveRequest;
import com.readme.domain.collect.entity.Article;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ArticleMapper {

    Article toEntity(ArticleSaveRequest request);
}
