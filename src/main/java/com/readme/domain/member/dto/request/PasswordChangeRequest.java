package com.readme.domain.member.dto.request;

import com.readme.domain.member.validation.PasswordRule;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;

@Getter
public class PasswordChangeRequest {

    @NotBlank(message = "현재 비밀번호를 입력해 주세요.")
    private String currentPassword;

    @PasswordRule
    private String newPassword;
}
