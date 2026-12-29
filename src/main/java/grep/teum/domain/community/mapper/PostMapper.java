package grep.teum.domain.community.mapper;

import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.community.dto.response.PostImageResponse;
import grep.teum.domain.community.dto.response.PostResponse;
import grep.teum.domain.community.dto.response.PostSummaryResponse;
import grep.teum.domain.community.entity.Post;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface PostMapper {

    @Mapping(target = "postId", source = "post.id")
    @Mapping(target = "author", source = "author")
    @Mapping(target = "isNotice", source = "post.notice")
    PostSummaryResponse toSummaryResponse(Post post, AuthorResponse author, long commentCount, long likeCount);

    @Mapping(target = "postId", source = "post.id")
    @Mapping(target = "author", source = "author")
    @Mapping(target = "isNotice", source = "post.notice")
    @Mapping(target = "isLiked", source = "isLiked")
    @Mapping(target = "isMine", source = "isMine")
    PostResponse toResponse(
            Post post,
            AuthorResponse author,
            long commentCount,
            long likeCount,
            boolean isLiked,
            boolean isMine,
            List<PostImageResponse> images);
}
