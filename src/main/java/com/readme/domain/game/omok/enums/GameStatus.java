package com.readme.domain.game.omok.enums;

/**
 * 판의 상태. 진행 중이거나, 누가 이겼거나, 판이 가득 차서 비겼다.
 */
public enum GameStatus {
    PLAYING,
    BLACK_WIN,
    WHITE_WIN,
    DRAW;

    public static GameStatus winOf(Stone stone) {
        return stone == Stone.BLACK ? BLACK_WIN : WHITE_WIN;
    }
}
