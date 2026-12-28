package grep.teum.domain.chat.service;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.entity.ChatRoom;
import grep.teum.domain.chat.entity.ChatRoomMessage;
import grep.teum.domain.chat.repository.ChatRoomMessageRepository;
import grep.teum.domain.chat.repository.ChatRoomRepository;
import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomMessageRepository chatRoomMessageRepository;
    private final FriendService friendService;
    private final MemberService memberService;

    // READ_COMMITTED: 상대가 동시에 먼저 만든 대화방도 다시 조회할 때 보여야 한다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatRoomMessageResponse createMessage(Long memberId, Long friendId, ChatMessageRequest request) {
        validateReceiver(memberId, friendId);
        String nickname = memberService.getMember(memberId).getNickname();
        ChatRoom chatRoom = getOrCreateChatRoom(memberId, friendId);
        ChatRoomMessage message =
                chatRoomMessageRepository.save(new ChatRoomMessage(chatRoom, memberId, request.getContent()));
        return new ChatRoomMessageResponse(
                message.getId(), memberId, nickname, message.getContent(), message.getCreatedAt());
    }

    // 탈퇴한 회원도 친구 줄은 남아 있어서, 친구인지 본 뒤 탈퇴했는지도 확인한다
    private void validateReceiver(Long memberId, Long friendId) {
        if (!friendService.existsFriendBetween(memberId, friendId)) {
            throw new BusinessException(ErrorCode.NOT_FRIEND_EXCEPTION);
        }
        memberService.getMember(friendId);
    }

    private ChatRoom getOrCreateChatRoom(Long memberId, Long friendId) {
        return chatRoomRepository.findBetween(memberId, friendId).orElseGet(() -> {
            chatRoomRepository.createIfAbsent(memberId, friendId, LocalDateTime.now());
            return chatRoomRepository.findBetween(memberId, friendId).orElseThrow();
        });
    }
}
