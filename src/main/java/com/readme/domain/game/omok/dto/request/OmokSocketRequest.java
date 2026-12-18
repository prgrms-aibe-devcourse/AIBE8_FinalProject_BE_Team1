package com.readme.domain.game.omok.dto.request;

// 오목 소켓 요청
// Integer 타입을 사용하는 이유는 null 값이 가능하기 때문
public record OmokSocketRequest(String type, Integer row, Integer col) {}
