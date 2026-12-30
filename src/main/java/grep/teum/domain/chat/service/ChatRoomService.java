package grep.teum.domain.chat.service;

import grep.teum.domain.chat.dto.ChatRoomMessageChangedEvent;
import grep.teum.domain.chat.dto.ChatRoomUnreadCount;
import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.dto.response.ChatRoomResponse;
import grep.teum.domain.chat.entity.ChatRoom;
import grep.teum.domain.chat.entity.ChatRoomMessage;
import grep.teum.domain.chat.mapper.ChatMessageMapper;
import grep.teum.domain.chat.repository.ChatRoomMessageRepository;
import grep.teum.domain.chat.repository.ChatRoomRepository;
import grep.teum.domain.community.validation.ProfanityChecker;
import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.member.service.MemberService;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.response.CursorResponse;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomService {

    private static final int PAGE_SIZE = 50;
    private static final int REVIEW_CONTEXT_SIZE = 10;

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomMessageRepository chatRoomMessageRepository;
    private final FriendService friendService;
    private final MemberService memberService;
    private final ProfanityChecker profanityChecker;
    private final ChatSanctionService chatSanctionService;
    private final ApplicationEventPublisher applicationEventPublisher;

    // 친구를 끊은 상대의 방도 나온다. 탈퇴한 상대는 nickname이 null이다
    public List<ChatRoomResponse> getRooms(Long memberId) {
        List<ChatRoomUnreadCount> rooms = chatRoomRepository.findUnreadCounts(memberId);
        Map<Long, String> nicknames = memberService.findNicknames(
                Stream.concat(Stream.of(memberId), rooms.stream().map(ChatRoomUnreadCount::memberId))
                        .toList());
        Map<Long, ChatRoomMessage> lastMessages =
                chatRoomMessageRepository
                        .findLastMessages(
                                rooms.stream().map(ChatRoomUnreadCount::roomId).toList())
                        .stream()
                        .collect(Collectors.toMap(
                                message -> message.getChatRoom().getId(), message -> message));
        Set<Long> friendshipIds = friendService.findFriendshipIds(memberId);
        return rooms.stream()
                .map(room -> {
                    String nickname = nicknames.get(room.memberId());
                    boolean active = nickname != null && friendshipIds.contains(room.friendshipId());
                    // 볼 수 있는 메시지가 있는 방만 목록에 나오므로 마지막 메시지가 꼭 있다
                    ChatRoomMessage last = lastMessages.get(room.roomId());
                    Long receiverId = last.getSenderId().equals(memberId) ? room.memberId() : memberId;
                    return new ChatRoomResponse(
                            room.roomId(),
                            room.memberId(),
                            nickname,
                            room.unreadCount(),
                            active,
                            toResponse(last, receiverId, nicknames.get(last.getSenderId())));
                })
                .toList();
    }

    @Transactional
    public void markRoomAsRead(Long memberId, Long roomId, Long messageId) {
        updateLastRead(getRoom(memberId, roomId).getId(), memberId, messageId);
    }

    @Transactional
    public void markAsRead(Long memberId, Long friendId, Long messageId) {
        chatRoomRepository
                .findLatestIdBetween(memberId, friendId)
                .ifPresent(roomId -> updateLastRead(roomId, memberId, messageId));
    }

    // 그 방에 실제로 있는 메시지까지만 읽은 것으로 저장한다. 없는 큰 번호를 저장하면 앞으로 올 메시지도 읽은 것이 된다
    private void updateLastRead(Long roomId, Long memberId, Long messageId) {
        chatRoomMessageRepository
                .findLastIdUpTo(roomId, messageId)
                .ifPresent(lastId -> chatRoomRepository.updateLastRead(roomId, memberId, lastId));
    }

    // READ_COMMITTED: 잠금을 기다리는 동안 상대가 보낸 메시지도 마지막 메시지로 보여야 한다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void leaveRoomById(Long memberId, Long roomId) {
        ChatRoom room = chatRoomRepository
                .findByIdForUpdate(roomId)
                .filter(found -> found.hasMember(memberId))
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND_EXCEPTION));
        leave(room, memberId);
    }

    // READ_COMMITTED: leaveRoomById와 같다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void leaveRoom(Long memberId, Long friendId) {
        chatRoomRepository
                .findLatestIdBetween(memberId, friendId)
                .flatMap(chatRoomRepository::findByIdForUpdate)
                .ifPresent(room -> leave(room, memberId));
    }

    // 상대의 목록과 대화는 그대로 둔다. 두 사람 모두에게 남은 메시지가 없을 때만 방을 지운다.
    // 탈퇴한 상대는 나간 것으로 본다 (POL-CHAT-24). 검토 중인 신고가 있으면 검토가 끝난 뒤에 지운다
    private void leave(ChatRoom room, Long memberId) {
        Long lastMessageId = chatRoomMessageRepository
                .findLastIdUpTo(room.getId(), Long.MAX_VALUE)
                .orElse(0L);
        room.leave(memberId, lastMessageId);
        if (!chatRoomMessageRepository.existsPendingReport(room.getId())) deleteIfAbandoned(room);
    }

    private void deleteIfAbandoned(ChatRoom room) {
        Long lastMessageId = chatRoomMessageRepository
                .findLastIdUpTo(room.getId(), Long.MAX_VALUE)
                .orElse(0L);
        List<Long> withdrawnIds = memberService.findWithdrawnIds();
        boolean lowLeft = room.getLowLeftMessageId() >= lastMessageId;
        boolean highLeft = room.getHighLeftMessageId() >= lastMessageId;
        if (lowLeft && highLeft
                || lowLeft && withdrawnIds.contains(room.getHighMemberId())
                || highLeft && withdrawnIds.contains(room.getLowMemberId())) {
            chatRoomMessageRepository.deleteAllByChatRoomIds(List.of(room.getId()));
            chatRoomRepository.deleteAllByIdInBatch(List.of(room.getId()));
        }
    }

    // 신고할 메시지를 가져온다. 나가기와 같은 대화방을 잠가서, 신고하는 사이에 메시지가 지워지지 않게 한다
    @Transactional
    public ChatRoomMessage getReportableMessage(Long memberId, Long messageId) {
        ChatRoomMessage message = findMessageForUpdate(messageId)
                .filter(found -> !found.isHidden() && found.getChatRoom().canSee(memberId, messageId))
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_MESSAGE_NOT_FOUND_EXCEPTION));
        if (message.getSenderId().equals(memberId)) {
            throw new BusinessException(ErrorCode.REPORT_NOT_ALLOWED_EXCEPTION);
        }
        return message;
    }

    // 관리자가 신고된 메시지를 검토할 때 쓴다. 대화방 전체는 보여 주지 않는다
    public List<ChatRoomMessageResponse> getMessagesAround(Long messageId) {
        ChatRoom room = chatRoomMessageRepository
                .findChatRoomIdById(messageId)
                .flatMap(chatRoomRepository::findById)
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_MESSAGE_NOT_FOUND_EXCEPTION));
        List<ChatRoomMessage> upToMessage =
                chatRoomMessageRepository.findAllByChatRoomIdAndIdGreaterThanAndIdLessThanOrderByIdDesc(
                        room.getId(), 0L, messageId + 1, Limit.of(REVIEW_CONTEXT_SIZE + 1));
        List<ChatRoomMessage> after = chatRoomMessageRepository.findAllByChatRoomIdAndIdGreaterThanOrderByIdAsc(
                room.getId(), messageId, Limit.of(REVIEW_CONTEXT_SIZE));
        return toResponses(
                room,
                Stream.concat(upToMessage.reversed().stream(), after.stream()).toList());
    }

    // 관리자가 신고를 처리할 때 쓴다. 가리면 보낸 회원에게 제재를 준다
    @Transactional
    public void changeHidden(Long messageId, boolean hidden) {
        findMessageForUpdate(messageId)
                .filter(message -> message.isHidden() != hidden)
                .ifPresent(message -> {
                    message.changeHidden(hidden);
                    if (hidden) {
                        chatSanctionService.createSanction(
                                message.getSenderId(), ReportTargetType.CHAT_ROOM_MESSAGE, messageId);
                    } else {
                        chatSanctionService.cancelSanction(ReportTargetType.CHAT_ROOM_MESSAGE, messageId);
                    }
                    publishChanged(message);
                });
    }

    private void publishChanged(ChatRoomMessage message) {
        ChatRoom room = message.getChatRoom();
        Long senderId = message.getSenderId();
        Long receiverId = room.getOtherMemberId(senderId);
        String nickname = memberService.findNicknames(List.of(senderId)).get(senderId);
        Set<Long> memberIds = Stream.of(senderId, receiverId)
                .filter(memberId -> room.canSee(memberId, message.getId()))
                .collect(Collectors.toSet());
        applicationEventPublisher.publishEvent(
                new ChatRoomMessageChangedEvent(toResponse(message, receiverId, nickname), memberIds));
    }

    // 검토하느라 남겨 둔 것을 지운다. 같은 대화방에 검토 중인 다른 신고가 있으면 그 신고를 처리할 때 지운다
    @Transactional
    public void deleteAfterReview(Long messageId) {
        findMessageForUpdate(messageId).ifPresent(message -> {
            ChatRoom room = message.getChatRoom();
            Long senderId = message.getSenderId();
            if (memberService.isCleared(senderId)) {
                chatSanctionService.deleteSanctionsByMemberIds(List.of(senderId));
                chatRoomMessageRepository.deleteAllByChatRoomIdsAndSenderIds(List.of(room.getId()), List.of(senderId));
            }
            if (chatRoomMessageRepository.existsPendingReport(room.getId())) return;
            // 모두 나간 뒤 다시 대화한 방은 남기고, 두 사람 모두에게 보이지 않는 지난 메시지만 지운다
            chatRoomMessageRepository.deleteAllUpTo(
                    room.getId(), Math.min(room.getLowLeftMessageId(), room.getHighLeftMessageId()));
            deleteIfAbandoned(room);
        });
    }

    // 대화방을 먼저 잠근다. 나가기와 같은 순서로 잠가야 서로 기다리는 교착이 생기지 않는다
    private Optional<ChatRoomMessage> findMessageForUpdate(Long messageId) {
        return chatRoomMessageRepository
                .findChatRoomIdById(messageId)
                .flatMap(chatRoomRepository::findByIdForUpdate)
                .flatMap(room -> chatRoomMessageRepository.findByIdForUpdate(messageId));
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
        return chatRoomRepository
                .findLatestIdBetween(memberId, friendId)
                .map(roomId -> getRoomMessages(memberId, roomId, cursor))
                .orElseGet(CursorResponse::empty);
    }

    public CursorResponse<ChatRoomMessageResponse> getRoomMessages(Long memberId, Long roomId, Long cursor) {
        ChatRoom room = getRoom(memberId, roomId);
        long beforeId = cursor == null ? Long.MAX_VALUE : cursor;
        List<ChatRoomMessage> found =
                chatRoomMessageRepository.findAllByChatRoomIdAndIdGreaterThanAndIdLessThanOrderByIdDesc(
                        roomId, room.getLeftMessageId(memberId), beforeId, Limit.of(PAGE_SIZE + 1));
        if (found.isEmpty()) return CursorResponse.empty();

        List<ChatRoomMessage> messages =
                found.stream().limit(PAGE_SIZE).toList().reversed();
        String nextCursor = String.valueOf(messages.getFirst().getId());
        return CursorResponse.of(toResponses(room, messages), nextCursor, found.size() > PAGE_SIZE);
    }

    // READ_COMMITTED: 상대가 동시에 먼저 만든 대화방도 다시 조회할 때 보여야 한다
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatRoomMessageResponse createMessage(Long memberId, Long friendId, ChatMessageRequest request) {
        chatSanctionService.validateNotSuspended(memberId);
        // 탈퇴한 회원도 친구 줄은 남아 있어서, 친구인지 본 뒤 탈퇴했는지도 확인한다
        Long friendshipId = friendService
                .findFriendshipId(memberId, friendId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FRIEND_EXCEPTION));
        memberService.getMember(friendId);
        String nickname = memberService.getMember(memberId).getNickname();
        ChatRoom chatRoom = getOrCreateChatRoom(friendshipId, memberId, friendId);
        String maskedContent = profanityChecker.maskProfanity(request.getContent());
        ChatRoomMessage message =
                chatRoomMessageRepository.save(new ChatRoomMessage(chatRoom, memberId, maskedContent));
        return toResponse(message, friendId, nickname);
    }

    // 남의 대화방이 있는지 알려 주지 않으려고 없는 방과 똑같이 답한다
    private ChatRoom getRoom(Long memberId, Long roomId) {
        return chatRoomRepository
                .findById(roomId)
                .filter(room -> room.hasMember(memberId))
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND_EXCEPTION));
    }

    private ChatRoom getOrCreateChatRoom(Long friendshipId, Long memberId, Long friendId) {
        return findRoomForShare(friendshipId).orElseGet(() -> {
            // 두 사람이 함께 만들면 교착이 생겨서 한 명씩 만들게 한다 (#429). 기다리는 동안 상대가 만들었을 수 있어서 다시 찾는다
            Long lockedId = friendService.lockFriendBetween(memberId, friendId);
            return findRoomForShare(lockedId)
                    .orElseGet(() -> chatRoomRepository.save(new ChatRoom(lockedId, memberId, friendId)));
        });
    }

    // 번호를 먼저 찾고 잠근다. 나가기와 같은 순서로 잠가야 서로 기다리는 교착이 생기지 않는다
    private Optional<ChatRoom> findRoomForShare(Long friendshipId) {
        return chatRoomRepository.findIdByFriendshipId(friendshipId).flatMap(chatRoomRepository::findByIdForShare);
    }

    private List<ChatRoomMessageResponse> toResponses(ChatRoom room, List<ChatRoomMessage> messages) {
        Map<Long, String> nicknames =
                memberService.findNicknames(List.of(room.getLowMemberId(), room.getHighMemberId()));
        return messages.stream()
                .map(message -> toResponse(
                        message, room.getOtherMemberId(message.getSenderId()), nicknames.get(message.getSenderId())))
                .toList();
    }

    private ChatRoomMessageResponse toResponse(ChatRoomMessage message, Long receiverId, String nickname) {
        return new ChatRoomMessageResponse(
                message.getId(),
                message.getChatRoom().getId(),
                message.getSenderId(),
                receiverId,
                nickname,
                message.isHidden() ? ChatMessageMapper.HIDDEN_CONTENT : message.getContent(),
                message.isHidden(),
                message.getCreatedAt());
    }
}
