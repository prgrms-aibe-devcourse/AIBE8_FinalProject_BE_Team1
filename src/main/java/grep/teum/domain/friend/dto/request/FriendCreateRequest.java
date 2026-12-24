package grep.teum.domain.friend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class FriendCreateRequest {

    @NotBlank(message = "친구 코드를 입력해 주세요.")
    private String friendCode;
}
