package grep.teum.domain.chat.listener;

import grep.teum.domain.chat.service.ChatRoomService;
import grep.teum.domain.chat.service.ChatSanctionService;
import grep.teum.domain.member.dto.MembersClearedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ChatMemberListener {

    private final ChatRoomService chatRoomService;
    private final ChatSanctionService chatSanctionService;

    // 회원 정리와 같은 트랜잭션에서 돈다. 여기서 실패하면 회원 정리도 취소되고 다음 날 다시 한다
    @EventListener
    public void handle(MembersClearedEvent event) {
        chatRoomService.deleteMessagesByMemberIds(event.memberIds());
        chatSanctionService.deleteSanctionsByMemberIds(event.memberIds());
    }
}
