package grep.teum.domain.game.omok.service;

import grep.teum.domain.game.omok.dto.Position;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;

/**
 * 오목 한 판. 차례·승패·둔 순서를 관리한다.
 *
 * <p>누가 두는지(stone)는 밖에서 받는다. 지금은 한 화면에서 번갈아 두니 화면이 차례 색을 보내고,
 * 실시간 대전을 붙이면 "이 접속자는 흑" 처럼 서버가 정한 색을 넣으면 된다.
 */
@Getter
public class OmokGame {

    // 대전에서 한 수에 주는 시간
    public static final Duration TURN_TIME = Duration.ofSeconds(30);
    // 같은 사람이 이만큼 연속으로 시간을 넘기면 진다
    public static final int MAX_TIMEOUTS = 3;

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
    // 이 시각까지 지금 차례인 사람이 둬야 한다. 혼자 두기 판과 끝난 판은 null
    private Instant deadline;
    // 색마다 연속으로 시간을 넘긴 횟수. 그 색이 돌을 두면 0으로 돌아간다
    @Getter(AccessLevel.NONE)
    private final Map<Stone, Integer> timeouts = new EnumMap<>(Stone.class);

    private boolean timedOut;
    // 판이 바뀔 때마다 1씩 오른다. 판마다 0부터 센다. 화면은 같은 판에서 가진 것보다 번호가 작은 판을 버린다 (늦게 도착한 옛 판이 새 판을 덮지 않게)
    private long version;
    // 무르기를 요청한 색. 요청이 없으면 null. 상대가 수락·거절하거나, 상대가 두거나 시간을 넘기면 없어진다
    private Stone undoRequestedBy;
    // 마지막 수에 대한 무르기가 거절됐는지. 한 수에 한 번만 요청한다. 돌이 놓여 마지막 수가 바뀌면 지운다.
    // 화면도 이 값으로 [무르기] 버튼을 끈다
    private boolean undoRejected;

    public OmokGame(String id) {
        this.id = id;
        this.blackMemberId = null;
        this.whiteMemberId = null;
    }

    // 대전 판. 만든 시각부터 흑의 첫 수 시간을 센다
    public OmokGame(String id, Long blackMemberId, Long whiteMemberId, Instant now) {
        this.id = id;
        this.blackMemberId = blackMemberId;
        this.whiteMemberId = whiteMemberId;
        this.deadline = now.plus(TURN_TIME);
    }

    /**
     * 혼자 두기에서 돌 두기. 대전 판은 마감을 함께 바꿔야 해서 시각을 받는 {@link #place(Stone, int, int, Instant)}로만 둔다.
     */
    public void place(Stone stone, int row, int col) {
        requireSolo();
        placeStone(stone, row, col);
    }

    /**
     * 대전에서 돌 두기. 둔 사람의 연속 시간 초과를 지우고, 판이 이어지면 다음 사람의 마감을 새로 정한다.
     */
    public void place(Stone stone, int row, int col, Instant now) {
        placeStone(stone, row, col);
        timeouts.remove(stone);
        deadline = status == GameStatus.PLAYING ? now.plus(TURN_TIME) : null;
    }

    private void placeStone(Stone stone, int row, int col) {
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

        // 2) 돌 놓기. 무르기 요청을 받은 사람이 답 대신 두면 요청은 없어진다
        version++;
        undoRequestedBy = null;
        undoRejected = false;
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

    public boolean isExpired(Instant now) {
        return deadline != null && !now.isBefore(deadline);
    }

    /**
     * 마감이 지났으면 지금 차례인 사람이 시간을 넘긴 것으로 처리한다. 돌 없이 차례만 넘어가고,
     * 같은 사람이 {@link #MAX_TIMEOUTS}번 연속이면 그 사람이 진다.
     *
     * @return 마감이 지나 판이 바뀌었으면 true
     */
    public boolean timeOutIfExpired(Instant now) {
        if (!isExpired(now)) {
            return false;
        }
        version++;
        undoRequestedBy = null;
        int count = timeouts.merge(turn, 1, Integer::sum);
        if (count >= MAX_TIMEOUTS) {
            status = GameStatus.winOf(turn.opposite());
            timedOut = true;
            deadline = null;
            return true;
        }
        turn = turn.opposite();
        deadline = now.plus(TURN_TIME);
        return true;
    }

    /**
     * 혼자 두기에서 마지막 한 수를 무른다. 이긴 수를 물러도 되고, 그러면 다시 진행 중이 된다.
     */
    public void undo() {
        requireSolo();
        if (moves.isEmpty() || resigned) {
            throw new BusinessException(ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
        }
        version++;
        takeBackLastMove();
        // 판이 끝난 상태면 차례가 넘어가지 않았으므로, 진행 중일 때만 차례를 되돌린다
        if (status == GameStatus.PLAYING) {
            turn = turn.opposite();
        }
        status = GameStatus.PLAYING;
        winLine = List.of();
    }

    /**
     * 대전에서 무르기 요청. 마지막 수를 둔 사람만, 상대가 답하기 전까지 한 번 요청한다.
     *
     * <p>마지막 수를 둔 사람이 요청하므로 지금은 상대 차례다. 시간은 상대 마감대로 계속 흐른다. 답을 미루는 쪽(상대)의 시간이 줄어든다.
     */
    public void requestUndo(Long memberId) {
        Stone stone = stoneOf(memberId);
        if (status != GameStatus.PLAYING) {
            throw new BusinessException(ErrorCode.OMOK_GAME_OVER_EXCEPTION);
        }
        // 마지막 수가 내 돌이고 지금 상대 차례여야 한다. 상대가 시간을 넘겨 내 차례로 돌아왔으면 무를 수 없다
        if (moves.isEmpty()
                || turn == stone
                || board.stoneAt(moves.getLast().row(), moves.getLast().col()) != stone) {
            throw new BusinessException(ErrorCode.OMOK_NOTHING_TO_UNDO_EXCEPTION);
        }
        // 답을 기다리는 중이거나, 이 수로 이미 요청했다가 거절됐으면 다시 요청할 수 없다 (거절 → 재요청으로 상대 시간을 줄이지 않게)
        if (undoRequestedBy != null || undoRejected) {
            throw new BusinessException(ErrorCode.OMOK_UNDO_ALREADY_REQUESTED_EXCEPTION);
        }
        version++;
        undoRequestedBy = stone;
    }

    /**
     * 대전에서 무르기 수락. 요청한 사람의 마지막 수를 빼고, 요청한 사람 차례로 되돌려 마감을 새로 정한다.
     */
    public void acceptUndo(Long memberId, Instant now) {
        requireUndoRequestTo(stoneOf(memberId));
        version++;
        takeBackLastMove();
        turn = undoRequestedBy;
        undoRequestedBy = null;
        deadline = now.plus(TURN_TIME);
    }

    // 대전에서 무르기 거절. 판은 그대로고 요청만 없어진다. 같은 수로는 다시 요청할 수 없다
    public void rejectUndo(Long memberId) {
        requireUndoRequestTo(stoneOf(memberId));
        version++;
        undoRequestedBy = null;
        undoRejected = true;
    }

    // 상대가 나에게 보낸 무르기 요청이 있어야 답할 수 있다. 내가 보낸 요청에는 내가 답하지 못한다
    private void requireUndoRequestTo(Stone stone) {
        if (undoRequestedBy == null || undoRequestedBy == stone) {
            throw new BusinessException(ErrorCode.OMOK_UNDO_NOT_REQUESTED_EXCEPTION);
        }
    }

    private void takeBackLastMove() {
        Position last = moves.removeLast();
        board.remove(last.row(), last.col());
    }

    /**
     * 혼자 두기에서 기권. 기권한 쪽의 상대가 이긴다.
     */
    public void resign(Stone stone) {
        requireSolo();
        endByResign(stone);
    }

    /**
     * 대전에서 기권. 회원 번호로 색을 찾고, 그 색의 상대가 이긴다. 끝난 판이라 마감도 없앤다.
     */
    public void resignBy(Long memberId) {
        endByResign(stoneOf(memberId));
        deadline = null;
    }

    private void endByResign(Stone stone) {
        if (status != GameStatus.PLAYING) {
            throw new BusinessException(ErrorCode.OMOK_GAME_OVER_EXCEPTION);
        }
        version++;
        undoRequestedBy = null;
        status = GameStatus.winOf(stone.opposite());
        resigned = true;
    }

    // 무르기·기권·시각 없는 돌 두기는 혼자 두기 판에서만 한다. 대전 판은 흑·백 회원이 정해져 있다
    private void requireSolo() {
        if (blackMemberId != null) {
            throw new BusinessException(ErrorCode.OMOK_NOT_PLAYER_EXCEPTION);
        }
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
