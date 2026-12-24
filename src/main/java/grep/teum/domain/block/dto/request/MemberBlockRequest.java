package grep.teum.domain.block.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class MemberBlockRequest {

    @NotNull(message = "차단할 회원을 입력해 주세요.")
    private Long memberId;
}
