package com.readme.domain.game.omok.enums;

/**
 * 돌 색. 흑이 먼저 둔다.
 */
public enum Stone {
    BLACK,
    WHITE;

    public Stone opposite() {
        return this == BLACK ? WHITE : BLACK;
    }
}
