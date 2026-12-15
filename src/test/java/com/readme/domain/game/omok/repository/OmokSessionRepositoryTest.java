package com.readme.domain.game.omok.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;

class OmokSessionRepositoryTest {

    private final OmokSessionRepository repository = new OmokSessionRepository();

    // ===== 예외: 없는 연결, 늦게 끊긴 옛 연결 =====

    @Test
    void 접속하지_않은_회원을_찾으면_빈_값이다() {
        assertThat(repository.findByMemberId(7L)).isEmpty();
    }

    @Test
    void 접속하지_않은_회원을_빼도_에러가_나지_않는다() {
        assertThatCode(() -> repository.deleteByMemberId(7L, mock(WebSocketSession.class)))
                .doesNotThrowAnyException();
    }

    @Test
    void 옛_연결이_늦게_끊겨도_새_연결은_남는다() {
        // 같은 회원이 탭 A에서 접속한 뒤 탭 B에서 다시 접속하고, 탭 A를 닫는 경우
        WebSocketSession tabA = mock(WebSocketSession.class);
        WebSocketSession tabB = mock(WebSocketSession.class);
        repository.save(7L, tabA);
        repository.save(7L, tabB);

        repository.deleteByMemberId(7L, tabA);

        assertThat(repository.findByMemberId(7L)).contains(tabB);
    }

    // ===== 정상: 넣고, 꺼내고, 뺀다 =====

    @Test
    void 접속한_회원의_연결을_찾는다() {
        WebSocketSession session = mock(WebSocketSession.class);

        repository.save(7L, session);

        assertThat(repository.findByMemberId(7L)).contains(session);
    }

    @Test
    void 끊긴_연결은_목록에서_빠진다() {
        WebSocketSession session = mock(WebSocketSession.class);
        repository.save(7L, session);

        repository.deleteByMemberId(7L, session);

        assertThat(repository.findByMemberId(7L)).isEmpty();
    }

    @Test
    void 같은_회원이_다시_접속하면_새_연결로_바뀐다() {
        WebSocketSession oldSession = mock(WebSocketSession.class);
        WebSocketSession newSession = mock(WebSocketSession.class);
        repository.save(7L, oldSession);

        repository.save(7L, newSession);

        assertThat(repository.findByMemberId(7L)).contains(newSession);
    }
}
