package grep.teum.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class ChatNicknameServiceTest {

    private static final Long MEMBER_ID = 990_351L;
    private static final Long OTHER_MEMBER_ID = 990_352L;
    private static final LocalDate TODAY = LocalDate.of(2099, 12, 24);

    @Autowired
    private ChatNicknameService chatNicknameService;

    @MockitoBean
    private ChatNicknameGenerator chatNicknameGenerator;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void deleteTestData() {
        jdbcTemplate.update("DELETE FROM chat_nickname WHERE member_id IN (?, ?)", MEMBER_ID, OTHER_MEMBER_ID);
    }

    @Test
    void 같은_날에는_같은_이름이고_다음_날에는_바뀐다() {
        // given
        given(chatNicknameGenerator.generate()).willReturn("배고픈 자바", "졸린 스프링");

        // when
        String first = chatNicknameService.getNicknameForUpdate(MEMBER_ID, TODAY);
        String second = chatNicknameService.getNicknameForUpdate(MEMBER_ID, TODAY);
        String nextDay = chatNicknameService.getNicknameForUpdate(MEMBER_ID, TODAY.plusDays(1));

        // then
        assertThat(second).isEqualTo(first);
        assertThat(nextDay).isEqualTo("졸린 스프링");
    }

    @Test
    void 같은_날_다른_회원과_이름이_겹치면_다시_만든다() {
        // given
        given(chatNicknameGenerator.generate()).willReturn("배고픈 자바", "배고픈 자바", "졸린 스프링");
        chatNicknameService.getNicknameForUpdate(MEMBER_ID, TODAY);

        // when
        String nickname = chatNicknameService.getNicknameForUpdate(OTHER_MEMBER_ID, TODAY);

        // then
        assertThat(nickname).isEqualTo("졸린 스프링");
    }
}
