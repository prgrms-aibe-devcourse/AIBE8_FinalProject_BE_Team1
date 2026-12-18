package com.readme.global.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class CursorResponseTest {

    @Test
    void 다음_페이지가_있으면_커서를_그대로_담는다() {
        CursorResponse<String> response = CursorResponse.of(List.of("a", "b"), "cursor", true);

        assertThat(response.items()).containsExactly("a", "b");
        assertThat(response.nextCursor()).isEqualTo("cursor");
        assertThat(response.hasNext()).isTrue();
    }

    @Test
    void 다음_페이지가_없으면_커서는_null이다() {
        CursorResponse<String> response = CursorResponse.of(List.of("a"), "cursor", false);

        assertThat(response.nextCursor()).isNull();
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    void empty는_빈_목록과_다음_없음을_준다() {
        CursorResponse<String> response = CursorResponse.empty();

        assertThat(response.items()).isEmpty();
        assertThat(response.nextCursor()).isNull();
        assertThat(response.hasNext()).isFalse();
    }
}
