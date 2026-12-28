package grep.teum.domain.chat.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import grep.teum.domain.chat.service.ChatMessageService;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ChatMessageCleanupSchedulerTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final ChatMessageService chatMessageService = mock(ChatMessageService.class);
    private final ChatMessageCleanupScheduler scheduler = new ChatMessageCleanupScheduler(chatMessageService);

    @Test
    void 지금부터_7일_전보다_먼저_보낸_메시지를_지운다() {
        // given
        LocalDateTime before = LocalDateTime.now(SEOUL).minusDays(7);

        // when
        scheduler.deleteOldMessages();

        // then
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(chatMessageService).deleteMessagesCreatedBefore(cutoff.capture());
        assertThat(cutoff.getValue()).isBetween(before, LocalDateTime.now(SEOUL).minusDays(7));
    }
}
