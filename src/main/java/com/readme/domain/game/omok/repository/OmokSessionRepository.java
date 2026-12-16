package com.readme.domain.game.omok.repository;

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

    public WebSocketSession save(Long memberId, WebSocketSession session) {
        sessions.put(memberId, session);
        return session;
    }

    public Optional<WebSocketSession> findByMemberId(Long id) {
        return Optional.ofNullable(sessions.get(id));
    }

    public void deleteByMemberId(Long memberId, WebSocketSession session) {
        sessions.remove(memberId, session);
    }
}
