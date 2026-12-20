package com.readme.domain.techfeed.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TechFeedSubscribeRequest(
        @NotBlank(message = "구독할 단어를 입력해 주세요.") @Size(max = 25, message = "구독할 단어는 25자까지 입력해 주세요.")
        String word) {}
