package com.readme.domain.member.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 회원·계정 정책의 비밀번호 규칙. 가입과 비밀번호 변경이 같이 쓴다.
 * 위반한 규칙마다 아래 메시지가 그대로 응답 errors에 담긴다.
 */
@NotBlank(message = "비밀번호를 입력해 주세요.")
// BCrypt는 72바이트까지만 쓰므로 최대 길이를 둔다
@Size(min = 8, max = 64, message = "비밀번호는 8자 이상 64자 이하로 입력해 주세요.")
@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s]).*$", message = "비밀번호는 영문, 숫자, 특수기호를 모두 넣어 주세요.")
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
public @interface PasswordRule {

    String message() default "비밀번호 규칙에 맞지 않습니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
