package grep.teum.domain.friend.listener;

import grep.teum.domain.block.dto.MemberBlockedEvent;
import grep.teum.domain.friend.service.FriendService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 차단하면 친구를 끊는다. 차단과 같은 트랜잭션에서 돌아서, 여기서 실패하면 차단도 함께 취소된다.
 */
@Component
@RequiredArgsConstructor
public class FriendBlockListener {

    private final FriendService friendService;

    @EventListener
    public void handle(MemberBlockedEvent event) {
        friendService.deleteFriend(event.blockerId(), event.blockedId());
    }
}
