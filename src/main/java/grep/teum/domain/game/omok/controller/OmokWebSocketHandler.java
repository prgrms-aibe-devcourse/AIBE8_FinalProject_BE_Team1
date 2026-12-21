package grep.teum.domain.game.omok.controller;

import grep.teum.domain.game.omok.dto.request.OmokSocketRequest;
import grep.teum.domain.game.omok.dto.response.OmokSocketErrorResponse;
import grep.teum.domain.game.omok.repository.OmokSessionRepository;
import grep.teum.domain.game.omok.service.OmokBattleService;
import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.omok.service.OmokMatchService;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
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

    private final OmokSessionRepository omokSessionRepository;
    private final OmokMatchService omokMatchService;
    private final OmokBattleService omokBattleService;
    private final OmokSocketSender omokSocketSender;
    private final GameRecordService gameRecordService;
    private final JsonMapper jsonMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("접속 세션 ID : {}", session.getId());
        Long memberId = (Long) session.getAttributes().get("memberId");
        log.info("접속한 회원 ID : {}", memberId);
        omokSessionRepository.save(memberId, session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        log.info("종료 세션 ID : {}, status : {}", session.getId(), status);
        Long memberId = (Long) session.getAttributes().get("memberId");
        omokSessionRepository.deleteByMemberId(memberId, session);

        // 이 회원의 연결이 하나도 안 남았을 때만
        if (omokSessionRepository.findByMemberId(memberId).isEmpty()) {
            omokMatchService.cancel(memberId);
        }
    }

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // 보낸 사람이 누구인지 가져오기
        Long memberId = (Long) session.getAttributes().get("memberId");
        log.info("메시지 회원 ID : {}, 내용 : {}", memberId, message.getPayload());

        try {
            // 화면 -> 서버로 보내는 메세지 모양 (글자 -> 객체)
            OmokSocketRequest request = jsonMapper.readValue(message.getPayload(), OmokSocketRequest.class);

            // MATCH 타입 메세지라면 match 메서드 호출
            if ("MATCH".equals(request.type())) {
                Optional<OmokGame> game = omokMatchService.match(memberId);

                // 게임이 만들어졌다면 두 사람의 닉네임·전적과 함께 알리기 (기다리는 중이라면 아무 동작 안하기 때문)
                if (game.isPresent()) {
                    omokSocketSender.sendMatched(
                            game.get(),
                            gameRecordService.getPlayer(game.get().getBlackMemberId()),
                            gameRecordService.getPlayer(game.get().getWhiteMemberId()));
                }
            }
            // MOVE 타입 메세지라면 돌을 두고 두 사람에게 판 전체 보내기
            else if ("MOVE".equals(request.type())) {
                omokSocketSender.sendBoard(omokBattleService.move(memberId, request.row(), request.col()));
            }
            // RESIGN 타입 메세지라면 보낸 사람이 지고 두 사람에게 끝난 판 전체 보내기
            else if ("RESIGN".equals(request.type())) {
                omokSocketSender.sendBoard(omokBattleService.resign(memberId));
            }
            // 무르기 요청·수락·거절도 판이 바뀌므로 두 사람에게 판 전체를 보낸다 (요청은 판의 undoRequestedBy에 담긴다)
            else if ("UNDO_REQUEST".equals(request.type())) {
                omokSocketSender.sendBoard(omokBattleService.requestUndo(memberId));
            } else if ("UNDO_ACCEPT".equals(request.type())) {
                omokSocketSender.sendBoard(omokBattleService.acceptUndo(memberId));
            } else if ("UNDO_REJECT".equals(request.type())) {
                omokSocketSender.sendBoard(omokBattleService.rejectUndo(memberId));
            }
        } catch (BusinessException e) {
            // 규칙에 안 맞는 요청이면 보낸 사람에게 에러 메세지 전송
            // WebSocket은 글로벌 예외 핸들러를 사용하지 못하므로 에러 메세지를 만들어서 전송함
            ErrorCode errorCode = e.getErrorCode();
            omokSocketSender.send(
                    memberId, new OmokSocketErrorResponse("ERROR", errorCode.name(), errorCode.getMessage()));
        }
    }
}
