package com.readme.domain.keyword.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
public class SubscribeRequest {

    @NotBlank(message = "구독할 단어를 입력해 주세요.")
    @Size(max = 25, message = "구독할 단어는 25자까지 입력해 주세요.")
    private String word;

    public void setWord(String word) {
        this.word = word;
    }
}
