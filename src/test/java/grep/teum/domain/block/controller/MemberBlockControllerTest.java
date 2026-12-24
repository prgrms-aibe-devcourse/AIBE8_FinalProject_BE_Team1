package grep.teum.domain.block.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberBlockControllerTest {

    private static final String URL = "/api/blocks";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    private Member me;
    private Member first;
    private Member second;

    @BeforeEach
    void setUp() {
        me = saveMember("block-me@test.com", "차단하는나", "BLOCKAPI01");
        first = saveMember("block-first@test.com", "차단첫째", "BLOCKAPI02");
        second = saveMember("block-second@test.com", "차단둘째", "BLOCKAPI03");
    }

    private Member saveMember(String email, String nickname, String friendCode) {
        return memberRepository.save(Member.createByEmail(email, "pw", nickname, friendCode));
    }

    private String bearer(Member member) {
        return "Bearer " + jwtProvider.createAccessToken(member.getId(), "USER");
    }

    private ResultActions block(Member blocker, Long targetId) throws Exception {
        return mockMvc.perform(post(URL)
                .header(HttpHeaders.AUTHORIZATION, bearer(blocker))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":%d}".formatted(targetId)));
    }

    private ResultActions unblock(Member blocker, Long targetId) throws Exception {
        return mockMvc.perform(
                delete(URL + "/{memberId}", targetId).header(HttpHeaders.AUTHORIZATION, bearer(blocker)));
    }

    private ResultActions getBlocks(Member member) throws Exception {
        return mockMvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk());
    }

    @Test
    void 로그인하지_않으면_401이다() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void 내가_차단한_회원만_최근에_차단한_순서로_온다() throws Exception {
        block(me, first.getId()).andExpect(status().isCreated());
        block(me, second.getId()).andExpect(status().isCreated());

        getBlocks(me)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].memberId").value(second.getId()))
                .andExpect(jsonPath("$[0].nickname").value("차단둘째"))
                .andExpect(jsonPath("$[1].memberId").value(first.getId()));
        getBlocks(first).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void 이미_차단한_회원을_또_차단하면_200이고_목록에_한_번만_나온다() throws Exception {
        block(me, first.getId()).andExpect(status().isCreated());
        block(me, first.getId()).andExpect(status().isOk());

        getBlocks(me).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void 나_자신은_차단할_수_없다() throws Exception {
        block(me, me.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SELF_BLOCK_EXCEPTION"));
    }

    @Test
    void 없거나_탈퇴한_회원은_차단할_수_없다() throws Exception {
        first.withdraw(LocalDateTime.now());

        block(me, first.getId())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND_EXCEPTION"));
        block(me, Long.MAX_VALUE).andExpect(status().isNotFound());
    }

    @Test
    void 차단할_회원을_보내지_않으면_400이다() throws Exception {
        block(me, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }

    @Test
    void 차단한_회원이_탈퇴하면_목록에서_빠지고_복구하면_다시_나온다() throws Exception {
        block(me, first.getId());

        first.withdraw(LocalDateTime.now());
        getBlocks(me).andExpect(jsonPath("$.length()").value(0));

        first.restore();
        getBlocks(me).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void 차단을_풀면_목록에서_빠지고_차단하지_않은_회원을_풀어도_204다() throws Exception {
        block(me, first.getId());

        unblock(me, first.getId()).andExpect(status().isNoContent());
        getBlocks(me).andExpect(jsonPath("$.length()").value(0));
        unblock(me, first.getId()).andExpect(status().isNoContent());
    }

    @Test
    void 상대가_한_차단은_풀_수_없다() throws Exception {
        block(first, me.getId());

        unblock(me, first.getId()).andExpect(status().isNoContent());

        getBlocks(first).andExpect(jsonPath("$[0].memberId").value(me.getId()));
    }
}
