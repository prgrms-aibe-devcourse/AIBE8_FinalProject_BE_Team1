package com.readme.domain.game.omok.service;

import com.readme.domain.game.omok.dto.Position;
import com.readme.domain.game.omok.enums.GameStatus;
import com.readme.domain.game.omok.enums.Stone;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

/**
 * 오목 한 판. 차례·승패·둔 순서를 관리한다.
 *
 * <p>누가 두는지(stone)는 밖에서 받는다. 지금은 한 화면에서 번갈아 두니 화면이 차례 색을 보내고,
 * 실시간 대전을 붙이면 "이 접속자는 흑" 처럼 서버가 정한 색을 넣으면 된다.
 */
@Getter
public class OmokGame {

    private final String id;
    private final OmokBoard board = new OmokBoard();
    // 둔 순서대로 쌓는다. 수 번호 표시와 무르기에 쓴다
    private final List<Position> moves = new ArrayList<>();
    // 먼저 들어온 사람이 blackMemberId에 회원 번호를 저장
    private final Long blackMemberId;
    private final Long whiteMemberId;
    private Stone turn = Stone.BLACK;
    private GameStatus status = GameStatus.PLAYING;
    private List<Position> winLine = List.of();
    private boolean resigned;

    public OmokGame(String id) {
        this.id = id;
        this.blackMemberId = null;
        this.whiteMemberId = null;
    }

    public OmokGame(String id, Long blackMemberId, Long whiteMemberId) {
        this.id = id;
        this.blackMemberId = blackMemberId;
        this.whiteMemberId = whiteMemberId;
    }

    public void place(Stone stone, int row, int col) {
        // 1) 둘 수 있는지 확인
        if (status != GameStatus.PLAYING) {
            throw new BusinessException(ErrorCode.OMOK_GAME_OVER_EXCEPTION);
        }
        if (stone != turn) {
            throw new BusinessException(ErrorCode.OMOK_NOT_YOUR_TURN_EXCEPTION);
        }
        if (!board.isInside(row, col)) {
            throw new BusinessException(ErrorCode.OMOK_OUT_OF_BOARD_EXCEPTION);
        }
        if (!board.isEmpty(row, col)) {
            throw new BusinessException(ErrorCode.OMOK_ALREADY_PLACED_EXCEPTION);
        }

        // 2) 돌 놓기
        board.put(stone, row, col);
        moves.add(new Position(row, col));

        // 3) 승패 확인: 다섯 개가 이어졌으면 승리, 판이 가득 찼으면 무승부
        winLine = board.findWinLine(row, col);
        if (!winLine.isEmpty()) {
            status = GameStatus.winOf(stone);
            return;
        }
        if (board.isFull()) {
            status = GameStatus.DRAW;
            return;
        }

        // 4) 차례 넘기기
        turn = turn.opposite();
    }

    /**
     * 마지막 한 수를 무른다. 이긴 수를 물러도 되고, 그러면 다시 진행 중이 된다.
     *
     * <p>실시간 대전에서는 상대가 허락했을 때만 부르도록 바꿔야 한다. (지금은 한 화면이라 바로 무름)
     */
    public void undo() {
        if (moves.isEmpty() || resigned) {
            throw new BusinessException(ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
        }
        Position last = moves.removeLast();
        // 판이 끝난 상태면 차례가 넘어가지 않았으므로, 진행 중일 때만 차례를 되돌린다
        if (status == GameStatus.PLAYING) {
            turn = turn.opposite();
        }
        board.remove(last.row(), last.col());
        status = GameStatus.PLAYING;
        winLine = List.of();
    }

    /**
     * 기권. 기권한 쪽의 상대가 이긴다.
     */
    public void resign(Stone stone) {
        if (status != GameStatus.PLAYING) {
            throw new BusinessException(ErrorCode.OMOK_GAME_OVER_EXCEPTION);
        }
        status = GameStatus.winOf(stone.opposite());
        resigned = true;
    }

    public Position getLastMove() {
        return moves.isEmpty() ? null : moves.getLast();
    }

    public Stone stoneOf(Long memberId) {
        // 흑 번호와 같으면 Stone.BLACK
        if (memberId.equals(blackMemberId)) {
            return Stone.BLACK;
        } else if (memberId.equals(whiteMemberId)) {
            return Stone.WHITE;
        } else {
            throw new BusinessException(ErrorCode.OMOK_NOT_PLAYER_EXCEPTION);
        }
    }
}
