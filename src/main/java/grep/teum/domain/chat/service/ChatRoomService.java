package grep.teum.domain.chat.service;

import grep.teum.domain.chat.dto.ChatRoomUnreadCount;
import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.dto.response.ChatRoomResponse;
import grep.teum.domain.chat.entity.ChatRoom;
import grep.teum.domain.chat.entity.ChatRoomMessage;
import grep.teum.domain.chat.repository.ChatRoomMessageRepository;
import grep.teum.domain.chat.repository.ChatRoomRepository;
import grep.teum.domain.community.validation.ProfanityChecker;
import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomService {

    private static final int PAGE_SIZE = 50;

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomMessageRepository chatRoomMessageRepository;
    private final FriendService friendService;
    private final MemberService memberService;
    private final ProfanityChecker profanityChecker;

    // 친구를 끊은 상대의 방도 나온다. 탈퇴한 상대는 nickname이 null이다
    public List<ChatRoomResponse> getRooms(Long memberId) {
        List<ChatRoomUnreadCount> rooms = chatRoomRepository.findUnreadCounts(memberId);
        Map<Long, String> nicknames = memberService.findNicknames(
                rooms.stream().map(ChatRoomUnreadCount::memberId).toList());
        return rooms.stream()
                .map(room -> new ChatRoomResponse(room.memberId(), nicknames.get(room.memberId()), room.unreadCount()))
                .toList();
    }

    // 그 방에 실제로 있는 메시지까지만 읽은 것으로 저장한다. 없는 큰 번호를 저장하면 앞으로 올 메시지도 읽은 것이 된다
    @Transactional
    public void markAsRead(Long memberId, Long friendId, Long messageId) {
        chatRoomRepository
                .findBetween(memberId, friendId)
                .ifPresent(room -> chatRoomMessageRepository
                        .findLastIdUpTo(room.getId(), messageId)
                        .ifPresent(lastId -> chatRoomRepository.updateLastRead(room.getId(), memberId, lastId)));
    }

    // 상대의 목록과 대화는 그대로 둔다. 두 사람 모두에게 남은 메시지가 없을 때만 방을 지운다.
    // 탈퇴한 상대는 나간 것으로 본다 (POL-CHAT-24)
    // READ_COMMITTED: 잠금을 기다리는 동안 상대가 보낸 메시지도 마지막 메시지로 보여야 한다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void leaveRoom(Long memberId, Long friendId) {
        chatRoomRepository.findBetweenForUpdate(memberId, friendId).ifPresent(room -> {
            Long lastMessageId = chatRoomMessageRepository
                    .findLastIdUpTo(room.getId(), Long.MAX_VALUE)
                    .orElse(0L);
            room.leave(memberId, lastMessageId);
            if (room.isLeftByBoth(lastMessageId)
                    || memberService.findWithdrawnIds().contains(friendId)) {
                chatRoomMessageRepository.deleteAllByChatRoomIds(List.of(room.getId()));
                chatRoomRepository.delete(room);
            }
        });
    }

    // 상대가 보낸 메시지는 남긴다. 상대에게도 볼 메시지가 없는 방은 통째로 지운다 (POL-CHAT-26)
    @Transactional
    public void deleteMessagesByMemberIds(Collection<Long> memberIds) {
        List<Long> roomIds = chatRoomRepository.findAllIdsByMemberIds(memberIds);
        chatRoomMessageRepository.deleteAllByChatRoomIdsAndSenderIds(roomIds, memberIds);

        List<Long> emptyRoomIds = chatRoomRepository.findAllIdsWithoutVisibleMessage(roomIds, memberIds);
        chatRoomMessageRepository.deleteAllByChatRoomIds(emptyRoomIds);
        chatRoomRepository.deleteAllByIdInBatch(emptyRoomIds);
    }

    // 친구를 끊어도 지난 대화는 볼 수 있어서 친구인지 확인하지 않고 두 사람의 대화방만 찾는다
    public CursorResponse<ChatRoomMessageResponse> getMessages(Long memberId, Long friendId, Long cursor) {
        Optional<ChatRoom> chatRoom = chatRoomRepository.findBetween(memberId, friendId);
        if (chatRoom.isEmpty()) return CursorResponse.empty();

        long beforeId = cursor == null ? Long.MAX_VALUE : cursor;
        List<ChatRoomMessage> found =
                chatRoomMessageRepository.findAllByChatRoomIdAndIdGreaterThanAndIdLessThanOrderByIdDesc(
                        chatRoom.get().getId(),
                        chatRoom.get().getLeftMessageId(memberId),
                        beforeId,
                        Limit.of(PAGE_SIZE + 1));
        if (found.isEmpty()) return CursorResponse.empty();

        List<ChatRoomMessage> messages =
                found.stream().limit(PAGE_SIZE).toList().reversed();
        Map<Long, String> nicknames = memberService.findNicknames(List.of(memberId, friendId));
        List<ChatRoomMessageResponse> responses = messages.stream()
                .map(message -> {
                    Long receiverId = message.getSenderId().equals(memberId) ? friendId : memberId;
                    return toResponse(message, receiverId, nicknames.get(message.getSenderId()));
                })
                .toList();
        String nextCursor = String.valueOf(messages.getFirst().getId());
        return CursorResponse.of(responses, nextCursor, found.size() > PAGE_SIZE);
    }

    // READ_COMMITTED: 상대가 동시에 먼저 만든 대화방도 다시 조회할 때 보여야 한다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatRoomMessageResponse createMessage(Long memberId, Long friendId, ChatMessageRequest request) {
        validateReceiver(memberId, friendId);
        String nickname = memberService.getMember(memberId).getNickname();
        ChatRoom chatRoom = getOrCreateChatRoom(memberId, friendId);
        String maskedContent = profanityChecker.maskProfanity(request.getContent());
        ChatRoomMessage message =
                chatRoomMessageRepository.save(new ChatRoomMessage(chatRoom, memberId, maskedContent));
        return toResponse(message, friendId, nickname);
    }

    // 탈퇴한 회원도 친구 줄은 남아 있어서, 친구인지 본 뒤 탈퇴했는지도 확인한다
    private void validateReceiver(Long memberId, Long friendId) {
        if (!friendService.existsFriendBetween(memberId, friendId)) {
            throw new BusinessException(ErrorCode.NOT_FRIEND_EXCEPTION);
        }
        memberService.getMember(friendId);
    }

    private ChatRoom getOrCreateChatRoom(Long memberId, Long friendId) {
        return chatRoomRepository.findBetweenForShare(memberId, friendId).orElseGet(() -> {
            // 대화방이 지워진 직후 두 사람이 함께 만들면 교착이 생겨서 한 명씩 만들게 한다 (#429)
            friendService.lockFriendBetween(memberId, friendId);
            chatRoomRepository.createIfAbsent(memberId, friendId, LocalDateTime.now());
            return chatRoomRepository.findBetweenForShare(memberId, friendId).orElseThrow();
        });
    }

    private ChatRoomMessageResponse toResponse(ChatRoomMessage message, Long receiverId, String nickname) {
        return new ChatRoomMessageResponse(
                message.getId(),
                message.getSenderId(),
                receiverId,
                nickname,
                message.getContent(),
                message.getCreatedAt());
    }
}
