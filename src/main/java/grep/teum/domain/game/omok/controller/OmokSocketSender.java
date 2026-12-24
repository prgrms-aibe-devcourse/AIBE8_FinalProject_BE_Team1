package grep.teum.domain.game.omok.controller;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.dto.OmokInvite;
import grep.teum.domain.game.omok.dto.OmokMatchResult;
import grep.teum.domain.game.omok.dto.OmokResumeResult;
import grep.teum.domain.game.omok.dto.response.OmokSocketBoardResponse;
import grep.teum.domain.game.omok.dto.response.OmokSocketInviteClosedResponse;
import grep.teum.domain.game.omok.dto.response.OmokSocketInviteResponse;
import grep.teum.domain.game.omok.dto.response.OmokSocketResponse;
import grep.teum.domain.game.omok.dto.response.OmokSocketResumeResponse;
import grep.teum.domain.game.omok.enums.OmokInviteCloseReason;
import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.json.JsonMapper;

/**
 * 오목 대전 편지를 회원의 WebSocket 연결로 보낸다. 메시지를 받은 핸들러와 시간 초과 스케줄러가 같이 쓴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OmokSocketSender {

    private final OmokSessionRepository omokSessionRepository;
    private final JsonMapper jsonMapper;

    // 흑, 백 두 사람에게 MATCHED 타입으로 전송. 화면은 deadline으로 흑의 첫 수 시간을 센다.
    // 두 사람 모두 같은 대국자 정보(black, white)를 받고, stone으로 자기 색을 안다
    public void sendMatched(OmokMatchResult match) throws IOException {
        OmokGame game = match.game();
        GamePlayerResponse black = match.black();
        GamePlayerResponse white = match.white();
        sendToBoth(
                game.getId(),
                game.getBlackMemberId(),
                game.getWhiteMemberId(),
                new OmokSocketResponse(
                        "MATCHED",
                        game.getId(),
                        Stone.BLACK,
                        game.getDeadline(),
                        black,
                        white,
                        game.isFriendGame() ? game.getWhiteMemberId() : null),
                new OmokSocketResponse(
                        "MATCHED",
                        game.getId(),
                        Stone.WHITE,
                        game.getDeadline(),
                        black,
                        white,
                        game.isFriendGame() ? game.getBlackMemberId() : null));
    }

    // 흑, 백 두 사람에게 같은 판 전체를 BOARD 타입으로 전송. 판 모양은 서비스가 잠근 채로 만든 스냅숏이다
    public void sendBoard(OmokBoardResult result) throws IOException {
        OmokSocketBoardResponse board = new OmokSocketBoardResponse("BOARD", result.game());
        sendToBoth(result.game().id(), result.blackMemberId(), result.whiteMemberId(), board, board);
    }

    // 다시 접속한 회원에게만 RESUMED 타입으로 전송
    public void sendResumed(Long memberId, OmokResumeResult resume) throws IOException {
        OmokBoardResult board = resume.board();
        Long opponentId = resume.stone() == Stone.BLACK ? board.whiteMemberId() : board.blackMemberId();
        send(
                memberId,
                new OmokSocketResumeResponse(
                        "RESUMED",
                        resume.stone(),
                        resume.black(),
                        resume.white(),
                        board.friendGame() ? opponentId : null,
                        board.game()));
    }

    // 초대 하나를 그 회원 쪽에서 본 모양으로 전송. 보낸 사람은 INVITE_SENT, 받은 사람은 INVITED
    public void sendInvite(Long memberId, OmokInvite invite) {
        sendOrLog(
                memberId,
                invite.isSentBy(memberId)
                        ? new OmokSocketInviteResponse(
                                "INVITE_SENT", invite.inviteeId(), invite.inviteeNickname(), invite.expiresAt())
                        : new OmokSocketInviteResponse(
                                "INVITED", invite.inviterId(), invite.inviterNickname(), invite.expiresAt()));
    }

    // 판이 되지 못하고 사라진 초대마다 두 사람에게 이유를 전송
    public void sendInvitesClosed(List<OmokInvite> invites, OmokInviteCloseReason reason) {
        for (OmokInvite invite : invites) {
            sendOrLog(
                    invite.inviterId(),
                    new OmokSocketInviteClosedResponse("INVITE_CLOSED", invite.inviteeId(), reason));
            sendOrLog(
                    invite.inviteeId(),
                    new OmokSocketInviteClosedResponse("INVITE_CLOSED", invite.inviterId(), reason));
        }
    }

    // 받는 사람에게 못 보내도 던지지 않는다. 던지면 이 메시지를 보낸 다른 사람의 연결이 끊긴다
    private void sendOrLog(Long memberId, Object message) {
        try {
            send(memberId, message);
        } catch (IOException | RuntimeException e) {
            log.warn("오목 초대 편지를 보내지 못했다. 회원 번호 : {}", memberId, e);
        }
    }

    // 모든 연결에 ping을 보낸다. 브라우저는 알아서 답한다. 한 연결이 실패해도 나머지에는 보낸다
    public void pingAll() {
        for (WebSocketSession session : omokSessionRepository.findAll()) {
            try {
                synchronized (session) {
                    session.sendMessage(new PingMessage());
                }
            } catch (IOException | RuntimeException e) {
                log.debug("ping을 보내지 못했다. 세션 ID : {}", session.getId(), e);
            }
        }
    }

    // 흑에게 못 보내도 백에게는 보낸다. 실패는 두 사람 모두에게 보내 본 뒤 던진다
    private void sendToBoth(String gameId, Long blackMemberId, Long whiteMemberId, Object toBlack, Object toWhite)
            throws IOException {
        IOException failure = null;
        try {
            send(blackMemberId, toBlack);
        } catch (IOException | RuntimeException e) {
            failure = new IOException("흑에게 오목 편지를 보내지 못했다. 판 번호 : " + gameId, e);
        }
        try {
            send(whiteMemberId, toWhite);
        } catch (IOException | RuntimeException e) {
            IOException whiteFailure = new IOException("백에게 오목 편지를 보내지 못했다. 판 번호 : " + gameId, e);
            if (failure == null) {
                failure = whiteFailure;
            } else {
                failure.addSuppressed(whiteFailure);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    // 회원 번호로 세션을 찾아서 편지 보내기
    public void send(Long memberId, Object message) throws IOException {
        Optional<WebSocketSession> session = omokSessionRepository.findByMemberId(memberId);
        if (session.isPresent()) {
            String payload = jsonMapper.writeValueAsString(message);
            // 한 연결에 두 스레드(메시지 처리, 시간 초과 스케줄러)가 동시에 쓰면 편지가 섞이거나 예외가 나서 연결마다 잠근다
            synchronized (session.get()) {
                session.get().sendMessage(new TextMessage(payload));
            }
        }
    }
}
