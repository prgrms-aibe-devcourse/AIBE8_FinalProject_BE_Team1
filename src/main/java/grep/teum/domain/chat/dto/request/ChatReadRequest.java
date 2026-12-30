package grep.teum.domain.chat.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class ChatReadRequest {

    @NotNull(message = "마지막으로 읽은 메시지 번호를 입력해 주세요.")
    private Long messageId;
}
