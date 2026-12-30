package grep.teum.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import grep.teum.domain.chat.entity.ChatSanction;
import grep.teum.domain.chat.repository.ChatSanctionRepository;
import grep.teum.domain.report.dto.response.SanctionResponse;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.domain.report.enums.SanctionType;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ChatSanctionServiceTest {

    private static final Long MEMBER_ID = 1L;

    private final ChatSanctionRepository chatSanctionRepository = mock(ChatSanctionRepository.class);
    private final ChatSanctionService chatSanctionService = new ChatSanctionService(chatSanctionRepository);
    private final LocalDateTime now = LocalDateTime.now();

    @Test
    void 첫_번째는_경고만_받는다() {
        assertSanction(getSanction(now.minusMinutes(1)), SanctionType.WARNING, null);
    }

    @Test
    void 스물네_시간_안에_또_가려지면_그때부터_72시간_금지된다() {
        LocalDateTime second = now.minusHours(1);

        assertSanction(getSanction(second.minusHours(24), second), SanctionType.THREE_DAYS, second.plusHours(72));
    }

    @Test
    void 스물네_시간이_지나_또_가려지면_다시_경고다() {
        LocalDateTime second = now.minusHours(1);

        assertSanction(getSanction(second.minusHours(24).minusSeconds(1), second), SanctionType.WARNING, null);
    }

    @Test
    void 금지된_적이_있고_30일이_지나기_전에_또_가려지면_그때부터_7일_금지된다() {
        LocalDateTime third = now.minusHours(1);

        assertSanction(
                getSanction(third.minusDays(31), third.minusDays(30), third),
                SanctionType.SEVEN_DAYS,
                third.plusDays(7));
    }

    @Test
    void 금지된_적이_있어도_30일이_지나_또_가려지면_경고부터_다시_시작한다() {
        // given
        LocalDateTime third = now.minusHours(1);
        LocalDateTime second = third.minusDays(30).minusSeconds(1);

        // when
        SanctionResponse sanction = getSanction(second.minusHours(1), second, third);

        // then
        assertSanction(sanction, SanctionType.WARNING, null);
        assertThat(sanction.count()).isEqualTo(1);
    }

    @Test
    void 마지막으로_가려지고_30일이_지나면_횟수가_0이_된다() {
        // given
        LocalDateTime second = now.minusDays(31);

        // when
        SanctionResponse sanction = getSanction(second.minusHours(1), second);

        // then
        assertThat(sanction).isEqualTo(new SanctionResponse(0, null, null));
    }

    @Test
    void 금지_기간이_끝나면_풀린다() {
        LocalDateTime second = now.minusHours(72);

        assertSanction(getSanction(second.minusHours(1), second), SanctionType.THREE_DAYS, null);
    }

    private SanctionResponse getSanction(LocalDateTime... hiddenTimes) {
        given(chatSanctionRepository.findAllByMemberIdOrderByCreatedAtAscIdAsc(MEMBER_ID))
                .willReturn(Arrays.stream(hiddenTimes)
                        .map(hiddenAt -> {
                            ChatSanction sanction = new ChatSanction(MEMBER_ID, ReportTargetType.CHAT_MESSAGE, 1L);
                            ReflectionTestUtils.setField(sanction, "createdAt", hiddenAt);
                            return sanction;
                        })
                        .toList());
        return chatSanctionService.getMySanction(MEMBER_ID);
    }

    private void assertSanction(SanctionResponse actual, SanctionType type, LocalDateTime suspendedUntil) {
        assertThat(actual.type()).isEqualTo(type);
        assertThat(actual.suspendedUntil()).isEqualTo(suspendedUntil);
    }
}
