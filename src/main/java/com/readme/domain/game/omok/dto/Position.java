package com.readme.domain.game.omok.dto;

/**
 * 판 위의 한 점. row는 위에서부터, col은 왼쪽부터 0으로 센다.
 */
public record Position(int row, int col) {}
