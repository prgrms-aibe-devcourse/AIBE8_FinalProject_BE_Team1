package com.readme.global.response;

import java.util.List;

public record CursorResponse<T>(List<T> items, String nextCursor, boolean hasNext) {

    public static <T> CursorResponse<T> of(List<T> items, String nextCursor, boolean hasNext) {
        return new CursorResponse<>(items, hasNext ? nextCursor : null, hasNext);
    }

    public static <T> CursorResponse<T> empty() {
        return new CursorResponse<>(List.of(), null, false);
    }
}
