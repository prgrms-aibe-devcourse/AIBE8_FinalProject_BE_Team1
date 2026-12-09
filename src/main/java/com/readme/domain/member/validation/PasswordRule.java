package com.readme.domain.member.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 회원·계정 정책의 비밀번호 규칙. 가입과 비밀번호 변경이 같이 쓴다.
 * 규칙은 검사 순서가 정해져 있지 않아서, 어느 규칙을 어겨도 아래 message 하나로 응답한다.
 */
@NotBlank
// BCrypt는 72바이트까지만 쓰므로 최대 길이를 둔다
@Size(min = 8, max = 64)
@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s]).*$")
@ReportAsSingleViolation
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
public @interface PasswordRule {

    String message() default "비밀번호는 8~64자이며 영문, 숫자, 특수기호를 모두 넣어 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
