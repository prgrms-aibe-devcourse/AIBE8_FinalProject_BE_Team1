package grep.teum.domain.friend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FriendControllerTest {

    private static final String URL = "/api/friends";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberBlockService memberBlockService;

    private Member first;
    private Member me;
    private Member second;

    // 내 id가 상대보다 클 때와 작을 때를 모두 지나도록 나를 가운데에 저장한다
    @BeforeEach
    void setUp() {
        first = saveMember("friend-first@test.com", "친구첫째", "FRIENDAP01");
        me = saveMember("friend-me@test.com", "친구하는나", "FRIENDAP02");
        second = saveMember("friend-second@test.com", "친구둘째", "FRIENDAP03");
    }

    private Member saveMember(String email, String nickname, String friendCode) {
        return memberRepository.save(Member.createByEmail(email, "pw", nickname, friendCode));
    }

    private String bearer(Member member) {
        return "Bearer " + jwtProvider.createAccessToken(member.getId(), "USER");
    }

    private ResultActions getProfile(Member member, String friendCode) throws Exception {
        return mockMvc.perform(
                get(URL + "/codes/{friendCode}", friendCode).header(HttpHeaders.AUTHORIZATION, bearer(member)));
    }

    private ResultActions add(Member member, String friendCode) throws Exception {
        return mockMvc.perform(post(URL)
                .header(HttpHeaders.AUTHORIZATION, bearer(member))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"friendCode\":\"%s\"}".formatted(friendCode)));
    }

    private ResultActions remove(Member member, Long friendId) throws Exception {
        return mockMvc.perform(delete(URL + "/{memberId}", friendId).header(HttpHeaders.AUTHORIZATION, bearer(member)));
    }

    private ResultActions getFriends(Member member) throws Exception {
        return mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk());
    }

    private void expectRejected(String friendCode, ResultMatcher status, String code) throws Exception {
        getProfile(me, friendCode)
                .andExpect(status)
                .andExpect(jsonPath("$.code").value(code));
        add(me, friendCode).andExpect(status).andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void 코드로_상대_닉네임을_확인해도_친구가_되지는_않는다() throws Exception {
        getProfile(me, first.getFriendCode())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("친구첫째"));

        getFriends(me).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 추가하면_양쪽_목록에_최신순으로_나온다() throws Exception {
        add(me, first.getFriendCode()).andExpect(status().isCreated());
        add(me, second.getFriendCode()).andExpect(status().isCreated());

        getFriends(me)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].memberId").value(second.getId()))
                .andExpect(jsonPath("$[0].nickname").value("친구둘째"))
                .andExpect(jsonPath("$[1].memberId").value(first.getId()));
        getFriends(first)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(me.getId()));
        getFriends(second).andExpect(jsonPath("$[0].memberId").value(me.getId()));
    }

    @Test
    void 없는_코드와_탈퇴한_회원은_없는_코드로_거절한다() throws Exception {
        first.withdraw(LocalDateTime.now());

        expectRejected("NOTEXIST", status().isNotFound(), "FRIEND_CODE_NOT_FOUND_EXCEPTION");
        expectRejected(first.getFriendCode(), status().isNotFound(), "FRIEND_CODE_NOT_FOUND_EXCEPTION");
    }

    @Test
    void 누가_막았든_차단_관계는_없는_코드로_거절한다() throws Exception {
        memberBlockService.createBlock(me.getId(), first.getId());
        memberBlockService.createBlock(second.getId(), me.getId());

        expectRejected(first.getFriendCode(), status().isNotFound(), "FRIEND_CODE_NOT_FOUND_EXCEPTION");
        expectRejected(second.getFriendCode(), status().isNotFound(), "FRIEND_CODE_NOT_FOUND_EXCEPTION");
    }

    @Test
    void 내_코드는_거절한다() throws Exception {
        expectRejected(me.getFriendCode(), status().isBadRequest(), "OWN_FRIEND_CODE_EXCEPTION");
    }

    @Test
    void 상대가_먼저_추가했어도_이미_친구면_거절한다() throws Exception {
        add(first, me.getFriendCode()).andExpect(status().isCreated());

        expectRejected(first.getFriendCode(), status().isConflict(), "ALREADY_FRIEND_EXCEPTION");
    }

    @Test
    void 코드를_비우면_400이다() throws Exception {
        add(me, " ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }

    @Test
    void 친구가_탈퇴하면_목록에서_빠지고_복구하면_다시_나온다() throws Exception {
        add(me, first.getFriendCode());

        first.withdraw(LocalDateTime.now());
        getFriends(me).andExpect(jsonPath("$.length()").value(0));

        first.restore();
        getFriends(me).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void 한_명이_지우면_양쪽에서_사라지고_다른_친구는_남는다() throws Exception {
        add(me, first.getFriendCode());
        add(me, second.getFriendCode());

        remove(first, me.getId()).andExpect(status().isNoContent());

        getFriends(first).andExpect(jsonPath("$.length()").value(0));
        getFriends(me)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(second.getId()));
        remove(first, me.getId()).andExpect(status().isNoContent());
    }

    @Test
    void 차단하면_친구가_끊기고_풀어도_돌아오지_않는다() throws Exception {
        add(me, first.getFriendCode());
        add(me, second.getFriendCode());

        memberBlockService.createBlock(first.getId(), me.getId());
        memberBlockService.deleteBlock(first.getId(), me.getId());

        getFriends(first).andExpect(jsonPath("$.length()").value(0));
        getFriends(me)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(second.getId()));
    }
}
