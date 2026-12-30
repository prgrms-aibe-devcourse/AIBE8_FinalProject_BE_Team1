package grep.teum.domain.chat.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import grep.teum.domain.chat.mapper.ChatMessageMapper;
import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class ChatRoomControllerTest {

    private static final String URL = "/api/chat/friends/{memberId}/messages";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private FriendService friendService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    private Member me;
    private Member friend;
    private Member stranger;

    @BeforeEach
    void setUp() {
        me = saveMember("chat-room-me@test.com", "일대일나", "CHATROOM01");
        friend = saveMember("chat-room-friend@test.com", "일대일친구", "CHATROOM02");
        stranger = saveMember("chat-room-stranger@test.com", "일대일남", "CHATROOM03");
        friendService.createFriend(me.getId(), friend.getFriendCode());
    }

    // 동시에 보내는 테스트가 다른 스레드에서 커밋해서 롤백으로 지워지지 않는다
    @AfterEach
    void deleteTestData() {
        List<Long> memberIds = List.of(me.getId(), friend.getId(), stranger.getId());
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM chat_room_message WHERE sender_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM chat_room WHERE low_member_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM friend WHERE low_member_id = ?", id));
        memberIds.forEach(id -> jdbcTemplate.update("DELETE FROM member WHERE id = ?", id));
    }

    @Test
    void 친구에게_보낸_메시지를_저장하고_두_회원_번호와_닉네임을_준다() throws Exception {
        // when
        ResultActions result = sendMessage(me, friend, "안녕");

        // then
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderId").value(me.getId()))
                .andExpect(jsonPath("$.receiverId").value(friend.getId()))
                .andExpect(jsonPath("$.nickname").value("일대일나"))
                .andExpect(jsonPath("$.content").value("안녕"));
        assertThat(countMessages()).isEqualTo(1);
    }

    @Test
    void 욕설은_별표로_저장되어_응답과_친구의_조회에_똑같이_나온다() throws Exception {
        // when
        ResultActions sent = sendMessage(me, friend, "야 씨1발 뭐해");
        ResultActions found = getMessages(friend, me, null);

        // then
        sent.andExpect(status().isCreated()).andExpect(jsonPath("$.content").value("야 *** 뭐해"));
        found.andExpect(jsonPath("$.items[0].content").value("야 *** 뭐해"));
    }

    @Test
    void 로그인하지_않고_보내면_401() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post(URL, friend.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"안녕\"}"));

        // then
        result.andExpect(status().isUnauthorized());
    }

    @Test
    void 친구가_아닌_회원에게_보내면_403이고_저장하지_않는다() throws Exception {
        // when
        ResultActions result = sendMessage(me, stranger, "안녕");

        // then
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_FRIEND_EXCEPTION"));
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 탈퇴한_친구에게_보내면_404이고_저장하지_않는다() throws Exception {
        // given
        friend.withdraw(LocalDateTime.now());
        memberRepository.save(friend);

        // when
        ResultActions result = sendMessage(me, friend, "안녕");

        // then
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND_EXCEPTION"));
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 공백만_있는_메시지는_400() throws Exception {
        // when
        ResultActions result = sendMessage(me, friend, "   ");

        // then
        result.andExpect(status().isBadRequest());
    }

    @Test
    void 두_사람이_동시에_첫_메시지를_보내도_대화방은_하나다() throws Exception {
        // given
        List<Callable<Integer>> requests = List.of(
                () -> sendMessage(me, friend, "내가 먼저").andReturn().getResponse().getStatus(),
                () -> sendMessage(friend, me, "내가 먼저").andReturn().getResponse().getStatus());

        // when
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            for (Future<Integer> future : executor.invokeAll(requests)) {
                statuses.add(future.get());
            }
        }

        // then
        assertThat(statuses).containsExactly(201, 201);
        assertThat(countRooms()).isEqualTo(1);
        assertThat(countMessages()).isEqualTo(2);
    }

    @Test
    void 주고받은_메시지가_두_사람의_조회에_똑같이_나온다() throws Exception {
        // given
        sendMessage(me, friend, "안녕").andExpect(status().isCreated());
        sendMessage(friend, me, "반가워").andExpect(status().isCreated());

        // when
        ResultActions myResult = getMessages(me, friend, null);
        ResultActions friendResult = getMessages(friend, me, null);

        // then
        for (ResultActions result : List.of(myResult, friendResult)) {
            result.andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(2))
                    .andExpect(jsonPath("$.items[0].content").value("안녕"))
                    .andExpect(jsonPath("$.items[0].senderId").value(me.getId()))
                    .andExpect(jsonPath("$.items[0].receiverId").value(friend.getId()))
                    .andExpect(jsonPath("$.items[0].nickname").value("일대일나"))
                    .andExpect(jsonPath("$.items[1].content").value("반가워"))
                    .andExpect(jsonPath("$.items[1].senderId").value(friend.getId()))
                    .andExpect(jsonPath("$.items[1].receiverId").value(me.getId()))
                    .andExpect(jsonPath("$.items[1].nickname").value("일대일친구"));
        }
    }

    @Test
    void 로그인하지_않고_조회하면_401() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get(URL, friend.getId()));

        // then
        result.andExpect(status().isUnauthorized());
    }

    @Test
    void 다른_회원이_조회하면_두_사람의_대화가_나오지_않는다() throws Exception {
        // given
        sendMessage(me, friend, "둘만의 대화").andExpect(status().isCreated());

        // when
        ResultActions withMe = getMessages(stranger, me, null);
        ResultActions withFriend = getMessages(stranger, friend, null);

        // then
        withMe.andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        withFriend.andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void 메시지가_51개면_최신_50개를_주고_커서로_나머지_하나를_준다() throws Exception {
        // given
        for (int number = 1; number <= 51; number++) {
            sendMessage(me, friend, "메시지 " + number).andExpect(status().isCreated());
        }

        // when
        ResultActions firstPage = getMessages(me, friend, null);
        String cursor = JsonPath.read(firstPage.andReturn().getResponse().getContentAsString(), "$.nextCursor");
        ResultActions secondPage = getMessages(me, friend, cursor);

        // then
        firstPage
                .andExpect(jsonPath("$.items.length()").value(50))
                .andExpect(jsonPath("$.items[0].content").value("메시지 2"))
                .andExpect(jsonPath("$.items[49].content").value("메시지 51"))
                .andExpect(jsonPath("$.hasNext").value(true));
        secondPage
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("메시지 1"))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 친구를_끊으면_보낼_수_없고_지난_대화는_조회할_수_있다() throws Exception {
        // given
        sendMessage(me, friend, "지난 대화").andExpect(status().isCreated());
        friendService.deleteFriend(me.getId(), friend.getId());

        // when
        ResultActions sent = sendMessage(me, friend, "새 메시지");
        ResultActions result = getMessages(me, friend, null);

        // then
        sent.andExpect(status().isForbidden());
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("지난 대화"));
    }

    @Test
    void 닉네임을_바꾸면_지난_메시지에도_바뀐_닉네임이_나온다() throws Exception {
        // given
        sendMessage(friend, me, "안녕").andExpect(status().isCreated());
        friend.changeNickname("일대일새이름", LocalDateTime.now());
        memberRepository.save(friend);

        // when
        ResultActions result = getMessages(me, friend, null);

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].nickname").value("일대일새이름"));
    }

    @Test
    void 최근에_대화한_순서로_내_대화방만_나온다() throws Exception {
        // given
        friendService.createFriend(me.getId(), stranger.getFriendCode());
        friendService.createFriend(friend.getId(), stranger.getFriendCode());
        sendMessage(me, stranger, "먼저 만든 방").andExpect(status().isCreated());
        sendMessage(me, friend, "나중에 만든 방").andExpect(status().isCreated());
        sendMessage(friend, stranger, "내가 없는 방").andExpect(status().isCreated());
        sendMessage(stranger, me, "다시 대화").andExpect(status().isCreated());

        // when
        ResultActions result = getRooms(me);

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].memberId").value(stranger.getId()))
                .andExpect(jsonPath("$[0].nickname").value("일대일남"))
                .andExpect(jsonPath("$[1].memberId").value(friend.getId()));
    }

    @Test
    void 상대가_보낸_메시지_가운데_읽지_않은_것만_센다() throws Exception {
        // given
        long firstId = sendAndGetId(friend, me, "읽은 메시지");
        sendMessage(friend, me, "안 읽은 메시지").andExpect(status().isCreated());
        sendMessage(me, friend, "내가 보낸 메시지").andExpect(status().isCreated());

        // when
        ResultActions read = markAsRead(me, friend, firstId);

        // then
        read.andExpect(status().isNoContent());
        getRooms(me).andExpect(jsonPath("$[0].unreadCount").value(1));
        getRooms(friend).andExpect(jsonPath("$[0].unreadCount").value(1));
    }

    @Test
    void 끝까지_읽으면_0이고_더_작은_번호를_보내도_다시_늘지_않는다() throws Exception {
        // given
        long firstId = sendAndGetId(friend, me, "첫 메시지");
        long lastId = sendAndGetId(friend, me, "마지막 메시지");

        // when
        markAsRead(me, friend, lastId).andExpect(status().isNoContent());
        markAsRead(me, friend, firstId).andExpect(status().isNoContent());

        // then
        getRooms(me).andExpect(jsonPath("$[0].unreadCount").value(0));
    }

    @Test
    void 방에_없는_큰_번호로_읽어도_그_뒤에_온_메시지는_안_읽은_것으로_센다() throws Exception {
        // given
        sendMessage(friend, me, "읽은 메시지").andExpect(status().isCreated());
        markAsRead(me, friend, Long.MAX_VALUE).andExpect(status().isNoContent());

        // when
        sendMessage(friend, me, "새 메시지").andExpect(status().isCreated());

        // then
        getRooms(me).andExpect(jsonPath("$[0].unreadCount").value(1));
    }

    @Test
    void 친구를_끊은_상대의_대화방도_나오고_읽을_수_있다() throws Exception {
        // given
        long messageId = sendAndGetId(friend, me, "지난 대화");
        friendService.deleteFriend(me.getId(), friend.getId());

        // when
        ResultActions read = markAsRead(me, friend, messageId);

        // then
        read.andExpect(status().isNoContent());
        getRooms(me)
                .andExpect(jsonPath("$[0].memberId").value(friend.getId()))
                .andExpect(jsonPath("$[0].unreadCount").value(0));
    }

    @Test
    void 메시지_번호_없이_읽음_처리하면_400() throws Exception {
        // when
        ResultActions result = markAsRead(me, friend, null);

        // then
        result.andExpect(status().isBadRequest());
    }

    @Test
    void 로그인하지_않으면_목록과_읽음_처리가_401() throws Exception {
        // when
        ResultActions rooms = mockMvc.perform(get("/api/chat/rooms"));
        ResultActions read = mockMvc.perform(put("/api/chat/friends/{memberId}/read", friend.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"messageId\":1}"));

        // then
        rooms.andExpect(status().isUnauthorized());
        read.andExpect(status().isUnauthorized());
    }

    @Test
    void 나가면_내_목록과_조회에서_빠지고_상대에게는_그대로_남는다() throws Exception {
        // given
        sendMessage(friend, me, "지난 대화");

        // when
        ResultActions result = leaveRoom(me, friend);

        // then
        result.andExpect(status().isNoContent());
        getRooms(me).andExpect(jsonPath("$.length()").value(0));
        getMessages(me, friend, null).andExpect(jsonPath("$.items.length()").value(0));
        getRooms(friend).andExpect(jsonPath("$[0].memberId").value(me.getId()));
        getMessages(friend, me, null).andExpect(jsonPath("$.items[0].content").value("지난 대화"));
    }

    @Test
    void 나간_뒤_새_메시지가_오면_방이_다시_나타나고_그_메시지만_보인다() throws Exception {
        // given
        sendMessage(friend, me, "나가기 전");
        leaveRoom(me, friend);

        // when
        sendMessage(friend, me, "나간 뒤");

        // then
        getRooms(me)
                .andExpect(jsonPath("$[0].memberId").value(friend.getId()))
                .andExpect(jsonPath("$[0].unreadCount").value(1));
        getMessages(me, friend, null)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("나간 뒤"));
    }

    @Test
    void 두_사람이_모두_나가면_대화방과_메시지를_지운다() throws Exception {
        // given
        sendMessage(friend, me, "지난 대화");
        leaveRoom(me, friend);

        // when
        leaveRoom(friend, me).andExpect(status().isNoContent());

        // then
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 먼저_나간_사람에게_새_메시지가_남아_있으면_상대가_나가도_지우지_않는다() throws Exception {
        // given
        sendMessage(friend, me, "나가기 전");
        leaveRoom(me, friend);
        sendMessage(friend, me, "나간 뒤");

        // when
        leaveRoom(friend, me);

        // then
        getRooms(friend).andExpect(jsonPath("$.length()").value(0));
        getMessages(me, friend, null).andExpect(jsonPath("$.items[0].content").value("나간 뒤"));
    }

    @Test
    void 다른_회원이_나가기를_불러도_두_사람의_대화방은_그대로다() throws Exception {
        // given
        sendMessage(friend, me, "둘만의 대화");

        // when
        leaveRoom(stranger, me).andExpect(status().isNoContent());

        // then
        getMessages(me, friend, null).andExpect(jsonPath("$.items.length()").value(1));
        getMessages(friend, me, null).andExpect(jsonPath("$.items.length()").value(1));
    }

    // 방을 지우는 사이에 메시지를 저장하면 외래 키 에러가 날 수 있다. 겹치는 순간이 매번 달라서 여러 번 해 본다
    @Test
    void 두_사람이_나가는_동안_메시지를_보내도_모두_성공한다() throws Exception {
        List<Callable<Integer>> requests = List.of(
                () -> leaveRoom(me, friend).andReturn().getResponse().getStatus(),
                () -> leaveRoom(friend, me).andReturn().getResponse().getStatus(),
                () -> sendMessage(friend, me, "겹친 메시지")
                        .andReturn()
                        .getResponse()
                        .getStatus(),
                () -> sendMessage(me, friend, "겹친 메시지")
                        .andReturn()
                        .getResponse()
                        .getStatus());
        try (ExecutorService executor = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 20; i++) {
                // when
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> future : executor.invokeAll(requests)) {
                    statuses.add(future.get());
                }

                // then
                assertThat(statuses).containsExactly(204, 204, 201, 201);
            }
        }
    }

    @Test
    void 로그인하지_않고_나가면_401() throws Exception {
        // when
        ResultActions result = mockMvc.perform(delete("/api/chat/friends/{memberId}/room", friend.getId()));

        // then
        result.andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴한_회원을_정리하면_그_회원이_보낸_메시지만_지운다() throws Exception {
        // given
        friendService.createFriend(me.getId(), stranger.getFriendCode());
        sendMessage(friend, me, "탈퇴할 친구의 말");
        sendMessage(me, friend, "내가 한 말");
        sendMessage(stranger, me, "다른 친구의 말");
        withdraw(friend);
        getMessages(me, friend, null).andExpect(jsonPath("$.items.length()").value(2));

        // when
        clearMembers(friend);

        // then
        getMessages(me, friend, null)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("내가 한 말"));
        getMessages(me, stranger, null).andExpect(jsonPath("$.items[0].content").value("다른 친구의 말"));
    }

    @Test
    void 상대가_탈퇴한_방에서_나가면_바로_지운다() throws Exception {
        // given
        sendMessage(friend, me, "탈퇴할 친구의 말");
        sendMessage(me, friend, "내가 한 말");
        withdraw(friend);

        // when
        leaveRoom(me, friend).andExpect(status().isNoContent());

        // then
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 내가_먼저_나간_방은_탈퇴한_상대를_정리할_때_지운다() throws Exception {
        // given
        sendMessage(friend, me, "탈퇴할 친구의 말");
        sendMessage(me, friend, "내가 한 말");
        leaveRoom(me, friend);
        withdraw(friend);

        // when
        clearMembers(friend);

        // then
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 두_사람이_차례로_탈퇴해_정리되면_대화방이_남지_않는다() throws Exception {
        // given
        sendMessage(friend, me, "먼저 탈퇴할 친구의 말");
        sendMessage(me, friend, "나중에 탈퇴할 내 말");
        withdraw(friend);
        withdraw(me);
        clearMembers(friend);
        assertThat(countMessages()).isEqualTo(1);

        // when
        clearMembers(me);

        // then
        assertThat(countRooms()).isZero();
        assertThat(countMessages()).isZero();
    }

    @Test
    void 다시_친구가_되면_새_대화방에서_시작하고_옛_대화방은_읽기만_할_수_있다() throws Exception {
        // given
        sendMessage(friend, me, "옛 대화");
        reconnectFriend();

        // when
        sendMessage(friend, me, "새 대화").andExpect(status().isCreated());

        // then
        getRooms(me)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].active").value(false))
                .andExpect(jsonPath("$[1].memberId").value(friend.getId()));
        getRoomMessages(me, getRoomId(me, 0))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("새 대화"));
        getRoomMessages(me, getRoomId(me, 1))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].content").value("옛 대화"));
    }

    @Test
    void 한_대화방을_읽거나_나가도_같은_상대의_다른_대화방은_그대로다() throws Exception {
        // given
        sendMessage(friend, me, "옛 대화");
        reconnectFriend();
        long newMessageId = sendAndGetId(friend, me, "새 대화");
        long newRoomId = getRoomId(me, 0);
        long oldRoomId = getRoomId(me, 1);

        // when
        performAs(me, put("/api/chat/rooms/{roomId}/read", newRoomId), "{\"messageId\":" + newMessageId + "}")
                .andExpect(status().isNoContent());

        // then
        getRooms(me)
                .andExpect(jsonPath("$[0].unreadCount").value(0))
                .andExpect(jsonPath("$[1].unreadCount").value(1));

        // when
        performAs(me, delete("/api/chat/rooms/{roomId}", oldRoomId), "").andExpect(status().isNoContent());

        // then
        getRooms(me)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].roomId").value(newRoomId));
        getRooms(friend).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void 다시_친구가_된_두_사람이_동시에_첫_메시지를_보내도_새_대화방은_하나다() throws Exception {
        // given
        sendMessage(friend, me, "옛 대화");
        reconnectFriend();
        List<Callable<Integer>> requests = List.of(
                () -> sendMessage(me, friend, "새 대화").andReturn().getResponse().getStatus(),
                () -> sendMessage(friend, me, "새 대화").andReturn().getResponse().getStatus());

        // when
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            for (Future<Integer> future : executor.invokeAll(requests)) {
                statuses.add(future.get());
            }
        }

        // then
        assertThat(statuses).containsExactly(201, 201);
        assertThat(countRooms()).isEqualTo(2);
    }

    @Test
    void 대화방_목록에_방마다_마지막_메시지와_보낸_시각이_온다() throws Exception {
        // given
        friendService.createFriend(me.getId(), stranger.getFriendCode());
        sendMessage(friend, me, "처음");
        sendMessage(me, friend, "마지막");
        sendMessage(stranger, me, "다른 방");

        // when & then
        getRooms(me)
                .andExpect(jsonPath("$[0].lastMessage.content").value("다른 방"))
                .andExpect(jsonPath("$[1].lastMessage.content").value("마지막"))
                .andExpect(jsonPath("$[1].lastMessage.senderId").value(me.getId()))
                .andExpect(jsonPath("$[1].lastMessage.nickname").value("일대일나"))
                .andExpect(jsonPath("$[1].lastMessage.createdAt").isNotEmpty());
    }

    @Test
    void 가려진_마지막_메시지는_내용_대신_안내가_온다() throws Exception {
        // given
        long messageId = sendAndGetId(friend, me, "가려질 메시지");
        jdbcTemplate.update("UPDATE chat_room_message SET hidden = true WHERE id = ?", messageId);

        // when & then
        getRooms(me)
                .andExpect(jsonPath("$[0].lastMessage.hidden").value(true))
                .andExpect(jsonPath("$[0].lastMessage.content").value(ChatMessageMapper.HIDDEN_CONTENT));
    }

    @Test
    void 나간_대화방은_새_메시지가_와야_목록에_나오고_그_메시지가_온다() throws Exception {
        // given
        sendMessage(friend, me, "나가기 전");
        leaveRoom(me, friend);
        getRooms(me).andExpect(jsonPath("$.length()").value(0));

        // when
        sendMessage(friend, me, "나간 뒤");

        // then
        getRooms(me).andExpect(jsonPath("$[0].lastMessage.content").value("나간 뒤"));
    }

    @Test
    void 내가_없는_대화방은_조회와_읽음과_나가기가_모두_404() throws Exception {
        // given
        sendMessage(friend, me, "둘만의 대화");
        long roomId = getRoomId(me, 0);

        // when & then
        getRoomMessages(stranger, roomId)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHAT_ROOM_NOT_FOUND_EXCEPTION"));
        performAs(stranger, put("/api/chat/rooms/{roomId}/read", roomId), "{\"messageId\":1}")
                .andExpect(status().isNotFound());
        performAs(stranger, delete("/api/chat/rooms/{roomId}", roomId), "").andExpect(status().isNotFound());
        getRoomMessages(me, roomId).andExpect(jsonPath("$.items.length()").value(1));
    }

    private void reconnectFriend() {
        friendService.deleteFriend(me.getId(), friend.getId());
        friendService.createFriend(me.getId(), friend.getFriendCode());
    }

    private long getRoomId(Member reader, int index) throws Exception {
        String response = getRooms(reader).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(response, "$[" + index + "].roomId").longValue();
    }

    private ResultActions getRoomMessages(Member reader, long roomId) throws Exception {
        return performAs(reader, get("/api/chat/rooms/{roomId}/messages", roomId), "");
    }

    private ResultActions performAs(Member member, MockHttpServletRequestBuilder request, String body)
            throws Exception {
        String accessToken = jwtProvider.createAccessToken(member.getId(), "USER");
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void withdraw(Member member) {
        member.withdraw(LocalDateTime.now());
        memberRepository.save(member);
    }

    // clearWithdrawnMembers()를 부르면 로컬 DB의 다른 회원까지 정리되므로 이벤트만 보낸다
    private void clearMembers(Member member) {
        eventPublisher.publishEvent(new MembersClearedEvent(List.of(member.getId())));
    }

    private Member saveMember(String email, String nickname, String friendCode) {
        return memberRepository.save(Member.createByEmail(email, "pw", nickname, friendCode));
    }

    private ResultActions sendMessage(Member sender, Member receiver, String content) throws Exception {
        String accessToken = jwtProvider.createAccessToken(sender.getId(), "USER");
        return mockMvc.perform(post(URL, receiver.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"" + content + "\"}"));
    }

    private long sendAndGetId(Member sender, Member receiver, String content) throws Exception {
        String response = sendMessage(sender, receiver, content)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.<Number>read(response, "$.id").longValue();
    }

    private ResultActions getRooms(Member reader) throws Exception {
        String accessToken = jwtProvider.createAccessToken(reader.getId(), "USER");
        return mockMvc.perform(get("/api/chat/rooms").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private ResultActions leaveRoom(Member leaver, Member other) throws Exception {
        String accessToken = jwtProvider.createAccessToken(leaver.getId(), "USER");
        return mockMvc.perform(delete("/api/chat/friends/{memberId}/room", other.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private ResultActions markAsRead(Member reader, Member other, Long messageId) throws Exception {
        String accessToken = jwtProvider.createAccessToken(reader.getId(), "USER");
        return mockMvc.perform(put("/api/chat/friends/{memberId}/read", other.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"messageId\":" + messageId + "}"));
    }

    private ResultActions getMessages(Member reader, Member other, String cursor) throws Exception {
        String accessToken = jwtProvider.createAccessToken(reader.getId(), "USER");
        MockHttpServletRequestBuilder request =
                get(URL, other.getId()).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        return mockMvc.perform(cursor == null ? request : request.param("cursor", cursor));
    }

    private int countRooms() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_room WHERE low_member_id IN (?, ?, ?)",
                Integer.class,
                me.getId(),
                friend.getId(),
                stranger.getId());
    }

    private int countMessages() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM chat_room_message WHERE sender_id IN (?, ?, ?)",
                Integer.class,
                me.getId(),
                friend.getId(),
                stranger.getId());
    }
}
