package com.readme.domain.news.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CategoryTest {

    @ParameterizedTest
    @CsvSource({
        "AI, AI, ai",
        "DEV, 개발/기술, dev",
        "SECURITY, 보안, security",
        "BIGTECH, 빅테크/산업, bigtech",
        "STARTUP, 스타트업/투자, startup",
        "ETC, 기타, etc"
    })
    void 카테고리마다_화면_이름과_확장자_없는_소문자_파일_이름이_있다(Category category, String displayName, String fileName) {
        assertThat(category.getDisplayName()).isEqualTo(displayName);
        assertThat(category.fileName()).isEqualTo(fileName).doesNotContain(".").isLowerCase();
    }
}
