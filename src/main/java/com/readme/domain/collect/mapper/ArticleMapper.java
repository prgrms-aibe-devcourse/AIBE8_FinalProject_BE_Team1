package com.readme.domain.collect.mapper;

import com.readme.domain.collect.dto.ArticleContent;
import com.readme.domain.collect.dto.ArticleSaveRequest;
import com.readme.domain.collect.entity.Article;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ArticleMapper {

    Article toEntity(ArticleSaveRequest request);

    ArticleContent toContent(Article article);

    List<ArticleContent> toContentList(List<Article> articles);
}
