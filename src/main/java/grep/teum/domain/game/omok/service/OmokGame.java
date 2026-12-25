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
import java.util.Optional;
import lombok.AccessLevel;
import lombok.Getter;

/**
 * 오목 대전 한 판. 차례·승패·둔 순서·한 수 마감·무르기 요청·연결 끊김을 관리한다.
 *
 * <p>누가 두는지는 회원 번호로 받고, 색은 판이 아는 흑·백 회원 번호로 정한다 ({@link #stoneOf(Long)}).
 */
@Getter
public class OmokGame {

    // 대전에서 한 수에 주는 시간
    public static final Duration TURN_TIME = Duration.ofSeconds(30);
    // 같은 사람이 이만큼 연속으로 시간을 넘기면 진다
    public static final int MAX_TIMEOUTS = 3;
    // 대국 중에 연결이 끊긴 사람을 이만큼 기다린다. 그 안에 다시 접속하지 않으면 진다.
    // 새로고침처럼 바로 다시 접속하는 경우만 살리고, 브라우저를 끄거나 연결을 끊으면 곧바로 진다
    public static final Duration RECONNECT_TIME = Duration.ofSeconds(3);

    // AI의 회원 번호. 회원 번호는 1부터라 실제 회원과 겹치지 않는다. AI는 언제나 백이다
    public static final Long AI_MEMBER_ID = 0L;

    private final String id;
    private final OmokBoard board = new OmokBoard();
    // 둔 순서대로 쌓는다. 수 번호 표시와 무르기에 쓴다
    private final List<Position> moves = new ArrayList<>();
    // 먼저 들어온 사람이 blackMemberId에 회원 번호를 저장
    private final Long blackMemberId;
    private final Long whiteMemberId;
    // 친구를 초대해 두는 판인지. 점수·전적에 세지 않고 상대 전적에만 남긴다
    private final boolean friendGame;
    private Stone turn = Stone.BLACK;
    private GameStatus status = GameStatus.PLAYING;
    private List<Position> winLine = List.of();
    private boolean resigned;
    // 이 시각까지 지금 차례인 사람이 둬야 한다. 끝난 판은 null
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
    // 연결이 끊긴 색마다 이 시각까지 다시 접속해야 한다. 연결된 색은 없다
    @Getter(AccessLevel.NONE)
    private final Map<Stone, Instant> reconnectDeadlines = new EnumMap<>(Stone.class);
    // 연결이 끊긴 사람이 다시 접속하지 않아 끝났는지
    private boolean disconnected;

    // 만든 시각부터 흑의 첫 수 시간을 센다
    public OmokGame(String id, Long blackMemberId, Long whiteMemberId, Instant now) {
        this(id, blackMemberId, whiteMemberId, false, now);
    }

    public OmokGame(String id, Long blackMemberId, Long whiteMemberId, boolean friendGame, Instant now) {
        this.id = id;
        this.blackMemberId = blackMemberId;
        this.whiteMemberId = whiteMemberId;
        this.friendGame = friendGame;
        this.deadline = now.plus(TURN_TIME);
    }

    /**
     * 돌 두기. 둔 사람의 연속 시간 초과를 지우고, 판이 이어지면 다음 사람의 마감을 새로 정한다.
     */
    public void place(Stone stone, int row, int col, Instant now) {
        placeStone(stone, row, col);
        timeouts.remove(stone);
        deadline = status == GameStatus.PLAYING ? now.plus(TURN_TIME) : null;
    }

    private void placeStone(Stone stone, int row, int col) {
        // 1) 둘 수 있는지 확인
        requirePlaying();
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
     * 대전에서 무르기 요청. 마지막 수를 둔 사람만, 상대가 답하기 전까지 한 번 요청한다.
     *
     * <p>마지막 수를 둔 사람이 요청하므로 지금은 상대 차례다. 시간은 상대 마감대로 계속 흐른다. 답을 미루는 쪽(상대)의 시간이 줄어든다.
     */
    public void requestUndo(Long memberId) {
        Stone stone = stoneOf(memberId);
        requirePlaying();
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
        Stone stone = stoneOf(memberId);
        requirePlaying();
        requireUndoRequestTo(stone);
        version++;
        takeBackLastMove();
        turn = undoRequestedBy;
        undoRequestedBy = null;
        deadline = now.plus(TURN_TIME);
    }

    // 대전에서 무르기 거절. 판은 그대로고 요청만 없어진다. 같은 수로는 다시 요청할 수 없다
    public void rejectUndo(Long memberId) {
        Stone stone = stoneOf(memberId);
        requirePlaying();
        requireUndoRequestTo(stone);
        version++;
        undoRequestedBy = null;
        undoRejected = true;
    }

    // 끝난 판은 바꾸지 않는다. 판을 기다리는 사이 다른 요청·시간 초과로 끝난 경우도 대국 중 기록이 없는 경우와 같은 코드로 거절한다
    private void requirePlaying() {
        if (status != GameStatus.PLAYING) {
            throw new BusinessException(ErrorCode.OMOK_NOT_PLAYING_EXCEPTION);
        }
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
     * 기권. 회원 번호로 색을 찾고, 그 색의 상대가 이긴다. 끝난 판이라 마감도 없앤다.
     */
    public void resignBy(Long memberId) {
        endByResign(stoneOf(memberId));
        deadline = null;
    }

    private void endByResign(Stone stone) {
        requirePlaying();
        version++;
        undoRequestedBy = null;
        status = GameStatus.winOf(stone.opposite());
        resigned = true;
    }

    /**
     * 대국 중 연결 끊김. 상대는 계속 둘 수 있고, 끊긴 사람의 한 수 시간도 그대로 흐른다.
     * 이미 기다리는 중이면 다시 접속할 시각을 늦추지 않는다.
     */
    public void disconnect(Long memberId, Instant now) {
        Stone stone = stoneOf(memberId);
        requirePlaying();
        if (reconnectDeadlines.putIfAbsent(stone, now.plus(RECONNECT_TIME)) == null) {
            version++;
        }
    }

    // 끊겼던 사람이 다시 접속했다. 끊긴 적 없으면(같은 회원의 새 탭) 판은 그대로다
    public void reconnect(Long memberId) {
        Stone stone = stoneOf(memberId);
        requirePlaying();
        if (reconnectDeadlines.remove(stone) != null) {
            version++;
        }
    }

    public boolean isReconnectExpired(Instant now) {
        return findReconnectExpired(now).isPresent();
    }

    /**
     * 다시 접속할 시각이 지난 사람이 진다.
     *
     * @return 그래서 판이 끝났으면 true
     */
    public boolean leaveIfReconnectExpired(Instant now) {
        Optional<Stone> left = findReconnectExpired(now);
        if (left.isEmpty()) {
            return false;
        }
        version++;
        undoRequestedBy = null;
        status = GameStatus.winOf(left.get().opposite());
        disconnected = true;
        deadline = null;
        return true;
    }

    // 다시 접속할 시각이 지난 색. 둘 다 지났으면 먼저 끊긴 색이다. 끝난 판은 더 기다리지 않는다
    private Optional<Stone> findReconnectExpired(Instant now) {
        if (status != GameStatus.PLAYING) {
            return Optional.empty();
        }
        return reconnectDeadlines.entrySet().stream()
                .filter(entry -> !now.isBefore(entry.getValue()))
                .min(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }

    // 끝난 판은 기다리는 사람이 없다
    public Map<Stone, Instant> getReconnectDeadlines() {
        return status == GameStatus.PLAYING ? Map.copyOf(reconnectDeadlines) : Map.of();
    }

    public boolean isAgainstAi() {
        return whiteMemberId.equals(AI_MEMBER_ID);
    }

    // 지금 차례인 사람의 시간이 시작된 뒤로 이만큼 지났는지
    public boolean hasThoughtFor(Duration thinkingTime, Instant now) {
        return deadline != null && !now.isBefore(deadline.minus(TURN_TIME).plus(thinkingTime));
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
