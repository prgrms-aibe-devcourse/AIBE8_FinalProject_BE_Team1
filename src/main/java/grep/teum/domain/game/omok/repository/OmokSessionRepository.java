package grep.teum.domain.game.omok.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;
import org.springframework.web.socket.WebSocketSession;

/**
 * 오목 대전에 접속한 회원의 WebSocket 연결 목록. memberId로 연결을 찾아 메시지를 보낸다.
 *
 * <p>살아 있는 연결이라 DB가 아니라 메모리에 둔다. 같은 회원이 다시 접속하면 새 연결로 덮어쓰고,
 * 옛 연결이 늦게 끊겨도 새 연결을 지우지 않도록 빼기는 "이 연결이 아직 그 자리에 있을 때만" 한다.
 */
@Repository
public class OmokSessionRepository {

    private final Map<Long, WebSocketSession> sessions = new ConcurrentHashMap<>();

    // 이 회원의 앞 연결이 있었으면 돌려준다. 부르는 쪽이 끊는다
    public Optional<WebSocketSession> save(Long memberId, WebSocketSession session) {
        return Optional.ofNullable(sessions.put(memberId, session));
    }

    // 지금 연결 전부. 목록을 복사해 주므로 도는 동안 접속하거나 끊겨도 괜찮다
    public List<WebSocketSession> findAll() {
        return List.copyOf(sessions.values());
    }

    public Optional<WebSocketSession> findByMemberId(Long id) {
        return Optional.ofNullable(sessions.get(id));
    }

    public void deleteByMemberId(Long memberId, WebSocketSession session) {
        sessions.remove(memberId, session);
    }
}
