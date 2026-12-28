package grep.teum.domain.community.mapper;

import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.community.dto.response.CommentResponse;
import grep.teum.domain.community.entity.Comment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface CommentMapper {

    @Mapping(target = "commentId", source = "comment.id")
    @Mapping(target = "author", source = "author")
    @Mapping(target = "isMine", source = "isMine")
    CommentResponse toResponse(Comment comment, AuthorResponse author, boolean isMine);
}
