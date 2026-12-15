package com.readme.domain.game.omok.dto.response;

import com.readme.domain.game.omok.dto.Position;
import com.readme.domain.game.omok.enums.GameStatus;
import com.readme.domain.game.omok.enums.Stone;
import java.util.List;

/**
 * 판 전체 상태. 화면은 이것만 받아서 처음부터 다시 그린다.
 *
 * <p>바뀐 것만 보내지 않고 매번 판 전체를 보낸다. 새로고침해도 한 번 다시 받으면 되고, 실시간 대전에서 메시지 하나를 놓쳐도 다음 응답으로 맞춰진다.
 *
 * @param board 15 x 15. 칸마다 "BLACK", "WHITE" 또는 null
 * @param lastMove 마지막 수. 둔 수가 없으면 null
 * @param moves 둔 순서. 첫 번째가 1수(흑)
 * @param winLine 이긴 줄의 돌 위치. 진행 중이거나 기권으로 끝났으면 빈 목록
 * @param resigned 기권으로 끝났는지 ("승리"와 "기권승" 구분)
 */
public record OmokGameResponse(
        String id,
        int size,
        Stone[][] board,
        Stone turn,
        GameStatus status,
        Position lastMove,
        List<Position> moves,
        List<Position> winLine,
        boolean resigned) {}
