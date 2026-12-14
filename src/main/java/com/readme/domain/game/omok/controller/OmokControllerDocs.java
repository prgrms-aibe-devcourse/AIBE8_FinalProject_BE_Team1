package com.readme.domain.game.omok.controller;

import com.readme.domain.game.omok.dto.request.MoveRequest;
import com.readme.domain.game.omok.dto.response.OmokGameResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

/**
 * OmokController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface OmokControllerDocs {

    @Operation(summary = "오목 새 판", description = "흑 차례로 시작하는 빈 판을 만든다. 판은 서버 메모리에 있어 서버를 다시 켜면 사라진다. 비로그인도 쓸 수 있다")
    @SecurityRequirements
    ResponseEntity<OmokGameResponse> createGame();

    @Operation(
            summary = "오목 판 보기",
            description = "판 번호로 판 전체(돌 배치·차례·상태·둔 순서·이긴 줄·기권 여부)를 준다. 없는 판은 404 OMOK_GAME_NOT_FOUND_EXCEPTION")
    @SecurityRequirements
    ResponseEntity<OmokGameResponse> getGame(@Parameter(description = "판 번호", example = "465cf32a") String gameId);

    @Operation(
            summary = "오목 돌 두기",
            description = "좌표(row·col, 0~14)에 돌을 두고 판 전체를 준다. 정확히 5개가 이어지면 승리, 판이 꽉 차면 무승부. "
                    + "끝난 판 409 OMOK_GAME_OVER_EXCEPTION, 상대 차례 409 OMOK_NOT_YOUR_TURN_EXCEPTION, "
                    + "판 밖 400 OMOK_OUT_OF_BOARD_EXCEPTION, 돌이 있는 자리 409 OMOK_ALREADY_PLACED_EXCEPTION")
    @SecurityRequirements
    ResponseEntity<OmokGameResponse> placeStone(
            @Parameter(description = "판 번호", example = "465cf32a") String gameId, MoveRequest request);
}
