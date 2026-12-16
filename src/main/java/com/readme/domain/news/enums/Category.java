package com.readme.domain.news.enums;

import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Category {
    AI("AI"),
    DEV("개발/기술"),
    SECURITY("보안"),
    BIGTECH("빅테크/산업"),
    STARTUP("스타트업/투자"),
    ETC("기타");

    private final String displayName;

    public String fileName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
