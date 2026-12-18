package com.readme.domain.game.omok.dto.response;

// 오목 소켓 판 응답. 돌을 둘 때마다 두 사람에게 판 전체를 보낸다
public record OmokSocketBoardResponse(String type, OmokGameResponse game) {}
