package com.readme.domain.game.omok.dto.request;

import com.readme.domain.game.omok.enums.Stone;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

// 기권하는 쪽의 돌 색. 지금은 한 화면이라 화면이 보내고, 실시간 대전에서는 서버가 정한 접속자의 색을 쓴다
@Getter
public class ResignRequest {

    @NotNull(message = "돌 색을 입력해 주세요.")
    private Stone stone;
}
