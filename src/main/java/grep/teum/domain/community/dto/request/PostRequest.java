package grep.teum.domain.community.dto.request;

import grep.teum.domain.collect.validation.CodePointSize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Getter;

@Getter
public class PostRequest {

    @NotBlank(message = "제목을 입력해 주세요.")
    @CodePointSize(max = 100, message = "제목은 100자 이하로 입력해 주세요.")
    private String title;

    @NotBlank(message = "내용을 입력해 주세요.")
    @CodePointSize(max = 5000, message = "내용은 5000자 이하로 입력해 주세요.")
    private String content;

    // 화면에서 링크로 열리므로 javascript: 같은 주소를 막는다
    @Pattern(regexp = "https?://\\S+", message = "출처 링크는 http:// 또는 https://로 시작해야 합니다.")
    @CodePointSize(max = 500, message = "출처 링크는 500자 이하로 입력해 주세요.")
    private String sourceUrl;

    // 붙일 사진 번호를 보일 순서대로. 비우면 사진이 없는 글이 된다
    @NotNull(message = "사진 번호 목록이 비어 있습니다.")
    @Size(max = 5, message = "사진은 5장까지 붙일 수 있습니다.")
    private List<@NotNull(message = "사진 번호가 비어 있습니다.") Long> imageIds = List.of();
}
