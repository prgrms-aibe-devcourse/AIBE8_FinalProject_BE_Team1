package grep.teum.domain.chat.scheduler;

import grep.teum.domain.chat.controller.ChatWebSocketHandler;
import grep.teum.domain.chat.controller.FriendChatWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChatPingScheduler {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final FriendChatWebSocketHandler friendChatWebSocketHandler;

    // 프록시가 조용한 연결을 끊지 않게 한다
    @Scheduled(fixedRate = 30_000)
    public void pingAll() {
        chatWebSocketHandler.pingAll();
        friendChatWebSocketHandler.pingAll();
    }
}
