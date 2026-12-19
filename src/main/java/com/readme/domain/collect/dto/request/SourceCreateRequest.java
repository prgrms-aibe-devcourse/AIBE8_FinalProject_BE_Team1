package com.readme.domain.collect.dto.request;

import com.readme.domain.collect.enums.SourceDomain;
import com.readme.domain.collect.enums.SourceFormat;
import com.readme.domain.collect.validation.ValidCron;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
public class SourceCreateRequest {

    @NotBlank(message = "출처 이름을 입력해 주세요.")
    @Size(max = 100, message = "출처 이름은 100자 이내로 입력해 주세요.")
    private String name;

    @Size(max = 50, message = "slug는 50자 이내로 입력해 주세요.")
    @Pattern(regexp = "[a-z0-9-]+", message = "slug는 영어 소문자와 숫자와 -만 입력해 주세요.")
    private String slug;

    @NotBlank(message = "출처 주소를 입력해 주세요.")
    @Size(max = 500, message = "출처 주소는 500자 이내로 입력해 주세요.")
    private String url;

    @NotNull(message = "출처 형식을 입력해 주세요.")
    private SourceFormat format;

    @NotNull(message = "출처 종류를 입력해 주세요.")
    private SourceDomain domain;

    @NotBlank(message = "수집 주기를 입력해 주세요.")
    @Size(max = 50, message = "수집 주기는 50자 이내로 입력해 주세요.")
    @ValidCron
    private String collectCron;

    @PositiveOrZero(message = "하루 호출 한도는 0 이상으로 입력해 주세요.")
    private Integer dailyLimit;

    @Size(max = 30, message = "수집기 키는 30자 이내로 입력해 주세요.")
    private String collectorKey;

    @Positive(message = "요약 길이는 1 이상으로 입력해 주세요.")
    private Integer summaryMaxLength;
}
