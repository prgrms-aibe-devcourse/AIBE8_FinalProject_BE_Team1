package grep.teum.domain.chat.dto.request;

import grep.teum.domain.collect.validation.CodePointSize;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class ChatMessageRequest {

    @NotBlank(message = "메시지를 입력해 주세요.")
    @CodePointSize(max = 300, message = "메시지는 300자 이하로 입력해 주세요.")
    private String content;
}
