package com.readme.domain.game.omok.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * 오목 대전 WebSocket 입구(/ws). 접속·메시지·끊김을 받는다.
 * 스프링은 이 핸들러를 하나만 만들어 모든 접속이 같이 쓴다. 지금 보낸 사람의 연결은 메서드 인자 session이다.
 */
@Slf4j
@Component
public class OmokWebSocketHandler extends TextWebSocketHandler {

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        log.info("접속 세션 ID : {}", session.getId());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        log.info("종료 세션 ID : {}, status : {}", session.getId(), status);
    }

    @Override
    public void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {

        session.sendMessage(new TextMessage(message.getPayload()));
        log.info("메시지 : {}", message.getPayload());
    }
}
