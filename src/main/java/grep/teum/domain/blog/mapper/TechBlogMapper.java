package grep.teum.domain.blog.mapper;

import grep.teum.domain.blog.dto.response.TechBlogArticleResponse;
import grep.teum.domain.blog.dto.response.TechBlogCompanyResponse;
import grep.teum.domain.collect.dto.ArticleContent;
import grep.teum.domain.collect.dto.SourceInfo;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TechBlogMapper {

    @Mapping(target = "content", source = "article.summary")
    @Mapping(target = "date", source = "article.publishedAt")
    @Mapping(target = "source", source = "sourceName")
    TechBlogArticleResponse toArticleResponse(ArticleContent article, String sourceName);

    @Mapping(target = "sourceId", source = "id")
    @Mapping(target = "fileName", source = "slug")
    TechBlogCompanyResponse toCompanyResponse(SourceInfo source);

    List<TechBlogCompanyResponse> toCompanyResponseList(List<SourceInfo> sources);
}
