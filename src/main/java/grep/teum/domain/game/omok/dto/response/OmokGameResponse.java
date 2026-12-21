package grep.teum.domain.game.omok.dto.response;

import grep.teum.domain.game.omok.dto.Position;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.enums.Stone;
import java.time.Instant;
import java.util.List;
import java.util.Map;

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
 * @param deadline 지금 차례인 사람이 이 시각까지 둬야 한다. 화면은 이 시각으로 남은 시간을 센다. 끝난 판은 null
 * @param timedOut 같은 사람이 연속으로 시간을 넘겨 끝났는지 ("승리"와 "시간승" 구분)
 * @param version 판 버전. 판이 바뀔 때마다 1씩 오른다. 같은 판(id) 안에서만 비교한다. 새 판은 0부터 다시 센다.
 *     화면은 같은 판에서 가진 것보다 작은 번호의 판을 버린다
 * @param undoRequestedBy 무르기를 요청한 색. 요청이 없으면 null. 요청받은 사람 화면에 수락·거절을 띄운다
 * @param undoRejected 마지막 수에 대한 무르기가 이미 거절됐는지. true면 그 수로는 다시 요청할 수 없다 (새 수를 두면 false)
 * @param reconnectDeadlines 연결이 끊긴 색 → 이 시각까지 다시 접속하지 않으면 진다. 끊긴 사람이 없거나 끝난 판은 빈 객체
 * @param disconnected 연결이 끊긴 사람이 다시 접속하지 않아 끝났는지 ("승리"와 "연결 끊김승" 구분)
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
        boolean resigned,
        Instant deadline,
        boolean timedOut,
        long version,
        Stone undoRequestedBy,
        boolean undoRejected,
        Map<Stone, Instant> reconnectDeadlines,
        boolean disconnected) {}
