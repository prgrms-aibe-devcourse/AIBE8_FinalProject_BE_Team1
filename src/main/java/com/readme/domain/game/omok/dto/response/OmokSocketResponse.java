package com.readme.domain.game.omok.dto.response;

import com.readme.domain.game.omok.enums.Stone;

// 오목 소켓 응답
public record OmokSocketResponse(String type, String gameId, Stone stone) {}
