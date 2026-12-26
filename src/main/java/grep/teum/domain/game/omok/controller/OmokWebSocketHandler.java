package grep.teum.domain.game.omok.controller;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.dto.OmokInvite;
import grep.teum.domain.game.omok.dto.OmokInviteResult;
import grep.teum.domain.game.omok.dto.OmokMatchResult;
import grep.teum.domain.game.omok.dto.request.OmokSocketRequest;
import grep.teum.domain.game.omok.dto.response.OmokSocketErrorResponse;
import grep.teum.domain.game.omok.enums.OmokInviteCloseReason;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.omok.service.OmokBattleService;
import grep.teum.domain.game.omok.service.OmokMatchService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.io.IOException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * 오목 대전 WebSocket 입구(/ws). 접속·메시지·끊김을 받는다.
 * 스프링은 이 핸들러를 하나만 만들어 모든 접속이 같이 쓴다. 지금 보낸 사람의 연결은 메서드 인자 session이다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OmokWebSocketHandler extends TextWebSocketHandler {

    // 같은 회원이 다른 창에서 접속해 끊긴다는 신호. 화면은 이 번호를 보고 다시 연결하지 않는다
    static final CloseStatus REPLACED = new CloseStatus(4001, "REPLACED");

    private final OmokSessionRepository omokSessionRepository;
    private final OmokMatchService omokMatchService;
    private final OmokBattleService omokBattleService;
    private final OmokSocketSender omokSocketSender;
    private final OmokBoardPublisher omokBoardPublisher;
    private final JsonMapper jsonMapper;
    // 연결 목록 바꾸기와 판의 끊김 표시를 한 번에 한 접속·끊김만 하도록 잠근다.
    // 잠그지 않으면 옛 연결이 끊기며 "남은 연결 없음"을 본 뒤, 새 연결이 다시 접속하고 나서야 끊김을 적어 접속한 사람이 진다
    private final Object connectionLock = new Object();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("접속 세션 ID : {}", session.getId());
        Long memberId = (Long) session.getAttributes().get("memberId");
        log.info("접속한 회원 ID : {}", memberId);
        Optional<OmokBoardResult> resumed;
        Optional<WebSocketSession> replaced;
        synchronized (connectionLock) {
            replaced = omokSessionRepository.save(memberId, session);
            resumed = omokBattleService.reconnect(memberId);
        }

        // 회원마다 연결은 하나다. 앞 연결은 이미 목록에서 빠져서 끊어도 대국에서 나간 것이 아니다
        if (replaced.isPresent()) {
            try {
                replaced.get().close(REPLACED);
            } catch (IOException e) {
                // 던지면 새 연결이 끊긴다. 앞 연결은 이미 죽어 있었던 것이다
                log.debug("앞 연결을 끊지 못했다. 세션 ID : {}", replaced.get().getId(), e);
            }
        }

        // 새로고침해도 아직 답할 수 있는 초대를 다시 보여 준다
        for (OmokInvite invite : omokMatchService.findInvites(memberId)) {
            omokSocketSender.sendInvite(memberId, invite);
        }

        // 대국 중이면 두 사람에게 다시 접속한 판을, 접속한 사람에게 이어서 둘 판과 색·대국자를 보낸다.
        // 판을 먼저 보낸다. 대국자를 찾다(DB) 실패해도 상대는 기다림이 끝난 것을 안다
        if (resumed.isPresent()) {
            omokBoardPublisher.publish(resumed.get());
            omokSocketSender.sendResumed(memberId, omokBattleService.resumeOf(memberId, resumed.get()));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        log.info("종료 세션 ID : {}, status : {}", session.getId(), status);
        Long memberId = (Long) session.getAttributes().get("memberId");
        Optional<OmokBoardResult> disconnected = Optional.empty();
        boolean noConnectionLeft;
        synchronized (connectionLock) {
            omokSessionRepository.deleteByMemberId(memberId, session);
            // 이 회원의 연결이 하나도 안 남았을 때만
            noConnectionLeft = omokSessionRepository.findByMemberId(memberId).isEmpty();
            if (noConnectionLeft) {
                disconnected = omokBattleService.disconnect(memberId);
            }
        }

        // 대기·초대 취소는 매칭 잠금을 쓴다. 매칭이 DB를 기다리는 동안 다른 회원의 접속·끊김까지 기다리지 않게 잠금 밖에서
        if (noConnectionLeft) {
            omokSocketSender.sendInvitesClosed(omokMatchService.leave(memberId), OmokInviteCloseReason.DISCONNECTED);
        }

        // 대국 중이었으면 상대에게 기다리는 판을 보낸다 (끊긴 사람은 연결이 없어 받지 않는다)
        if (disconnected.isPresent()) {
            omokBoardPublisher.publish(disconnected.get());
        }
    }

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // 보낸 사람이 누구인지 가져오기
        Long memberId = (Long) session.getAttributes().get("memberId");
        log.debug("메시지 회원 ID : {}, 내용 : {}", memberId, message.getPayload());

        try {
            // 화면 -> 서버로 보내는 메세지 모양 (글자 -> 객체)
            OmokSocketRequest request = jsonMapper.readValue(message.getPayload(), OmokSocketRequest.class);

            // MATCH 타입 메세지라면 match 메서드 호출
            if ("MATCH".equals(request.type())) {
                Optional<OmokMatchResult> match = omokMatchService.match(memberId);

                // 게임이 만들어졌다면 두 사람의 닉네임·전적과 함께 알리기 (기다리는 중이라면 아무 동작 안하기 때문)
                if (match.isPresent()) {
                    sendMatched(match.get());
                }
            }
            // MATCH_AI 타입 메세지라면 기다리지 않고 AI와 연습 판 시작하기
            else if ("MATCH_AI".equals(request.type())) {
                sendMatched(omokMatchService.matchWithAi(memberId));
            }
            // CANCEL 타입 메세지라면 대기 줄에서 빼기. 대기 중이 아니면(이미 매칭됨 포함) 아무 일도 하지 않는다
            else if ("CANCEL".equals(request.type())) {
                omokMatchService.cancel(memberId);
            }
            // INVITE 타입 메세지라면 두 사람에게 초대 보내기. 서로 초대했으면 바로 판이 생긴다
            else if ("INVITE".equals(request.type())) {
                OmokInviteResult result = omokMatchService.invite(memberId, request.friendId());
                if (result.match() != null) {
                    sendMatched(result.match());
                } else {
                    omokSocketSender.sendInvite(request.friendId(), result.invite());
                    omokSocketSender.sendInvite(memberId, result.invite());
                }
            }
            // 초대 수락·거절은 friendId가 초대한 사람, 취소는 내가 보낸 초대
            else if ("INVITE_ACCEPT".equals(request.type())) {
                sendMatched(omokMatchService.acceptInvite(memberId, request.friendId()));
            } else if ("INVITE_REJECT".equals(request.type())) {
                omokSocketSender.sendInvitesClosed(
                        omokMatchService.rejectInvite(memberId, request.friendId()), OmokInviteCloseReason.REJECTED);
            } else if ("INVITE_CANCEL".equals(request.type())) {
                omokSocketSender.sendInvitesClosed(
                        omokMatchService.cancelInvite(memberId), OmokInviteCloseReason.CANCELED);
            }
            // MOVE 타입 메세지라면 돌을 두고 두 사람에게 판 전체 보내기
            else if ("MOVE".equals(request.type())) {
                omokBoardPublisher.publish(omokBattleService.move(memberId, request.row(), request.col()));
            }
            // RESIGN 타입 메세지라면 보낸 사람이 지고 두 사람에게 끝난 판 전체 보내기
            else if ("RESIGN".equals(request.type())) {
                omokBoardPublisher.publish(omokBattleService.resign(memberId));
            }
            // 무르기 요청·수락·거절도 판이 바뀌므로 두 사람에게 판 전체를 보낸다 (요청은 판의 undoRequestedBy에 담긴다)
            else if ("UNDO_REQUEST".equals(request.type())) {
                omokBoardPublisher.publish(omokBattleService.requestUndo(memberId));
            } else if ("UNDO_ACCEPT".equals(request.type())) {
                omokBoardPublisher.publish(omokBattleService.acceptUndo(memberId));
            } else if ("UNDO_REJECT".equals(request.type())) {
                omokBoardPublisher.publish(omokBattleService.rejectUndo(memberId));
            }
        } catch (BusinessException e) {
            // 규칙에 안 맞는 요청이면 보낸 사람에게 에러 메세지 전송
            // WebSocket은 글로벌 예외 핸들러를 사용하지 못하므로 에러 메세지를 만들어서 전송함
            ErrorCode errorCode = e.getErrorCode();
            omokSocketSender.send(
                    memberId, new OmokSocketErrorResponse("ERROR", errorCode.name(), errorCode.getMessage()));
        }
    }

    // 대국을 시작해서 사라진 초대를 먼저 알리고, 두 대국자에게 판을 알린다
    private void sendMatched(OmokMatchResult match) throws IOException {
        omokSocketSender.sendInvitesClosed(match.closedInvites(), OmokInviteCloseReason.PLAYING);
        omokSocketSender.sendMatched(match);
    }
}
