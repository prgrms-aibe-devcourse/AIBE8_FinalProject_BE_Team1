package com.readme.domain.collect.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.scheduling.support.CronExpression;

public class ValidCronValidator implements ConstraintValidator<ValidCron, String> {

    private static final int FIELD_COUNT = 6;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) return true;
        return value.strip().split("\\s+").length == FIELD_COUNT && CronExpression.isValidExpression(value);
    }
}
