package com.readme.domain.game.omok.dto.request;

import com.readme.domain.game.omok.enums.Stone;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

// 지금은 한 화면에서 둘이 번갈아 두어서 화면이 차례 색(stone)을 보낸다.
// 실시간 대전에서는 접속자에게 서버가 정한 색을 쓰고 stone은 받지 않는다
@Getter
public class MoveRequest {

    @NotNull(message = "돌 색을 입력해 주세요.")
    private Stone stone;

    @NotNull(message = "행을 입력해 주세요.")
    private Integer row;

    @NotNull(message = "열을 입력해 주세요.")
    private Integer col;
}
