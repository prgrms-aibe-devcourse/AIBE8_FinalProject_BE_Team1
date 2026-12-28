package grep.teum.domain.community.dto.request;

import grep.teum.domain.collect.validation.CodePointSize;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class CommentRequest {

    @NotBlank(message = "댓글을 입력해 주세요.")
    @CodePointSize(max = 500, message = "댓글은 500자 이하로 입력해 주세요.")
    private String content;
}
