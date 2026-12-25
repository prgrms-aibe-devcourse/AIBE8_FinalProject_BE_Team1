package grep.teum.domain.game.omok.dto;

import grep.teum.domain.game.omok.dto.response.OmokGameResponse;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.service.OmokGame;

/**
 * 판이 바뀐 뒤 두 사람에게 보낼 것. 판 모양(game)은 판을 잠근 채로 만든 스냅숏이라, 보내는 동안 다른 스레드가 판을 바꿔도 섞이지 않는다.
 */
public record OmokBoardResult(Long blackMemberId, Long whiteMemberId, boolean friendGame, OmokGameResponse game) {

    // 이 변경으로 판이 끝났는지. 끝난 판은 다시 바뀌지 않아서, 판마다 끝난 결과는 한 번만 나온다
    public boolean isOver() {
        return game.status() != GameStatus.PLAYING;
    }

    // AI와 둔 판은 전적·점수·연승에 남기지 않는다. 남기면 AI만 이겨서 랭킹을 올릴 수 있다
    public boolean isRecordable() {
        return isOver() && !whiteMemberId.equals(OmokGame.AI_MEMBER_ID);
    }
}
