package com.readme.domain.keyword.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class SubscribeRequest {

    @NotBlank(message = "구독할 단어를 입력해 주세요.")
    private String word;

    public void setWord(String word) {
        this.word = word;
    }
}
