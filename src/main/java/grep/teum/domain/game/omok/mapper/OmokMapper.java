package grep.teum.domain.game.omok.mapper;

import grep.teum.domain.game.omok.dto.response.OmokGameResponse;
import grep.teum.domain.game.omok.service.OmokBoard;
import grep.teum.domain.game.omok.service.OmokGame;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OmokMapper {

    // 판과 둔 순서는 복사해서 담는다. 응답을 만든 뒤 판이 바뀌어도 응답 값은 그대로다
    public OmokGameResponse toResponse(OmokGame game) {
        return new OmokGameResponse(
                game.getId(),
                OmokBoard.SIZE,
                game.getBoard().snapshot(),
                game.getTurn(),
                game.getStatus(),
                game.getLastMove(),
                List.copyOf(game.getMoves()),
                game.getWinLine(),
                game.isResigned(),
                game.getDeadline(),
                game.isTimedOut(),
                game.getVersion(),
                game.getUndoRequestedBy(),
                game.isUndoRejected(),
                game.getReconnectDeadlines(),
                game.isDisconnected());
    }
}
