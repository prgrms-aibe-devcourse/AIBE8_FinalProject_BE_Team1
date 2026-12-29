package grep.teum.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class ChatMessageServiceTest {

    private static final Long MEMBER_ID = 990_388L;
    // 로컬 DB의 실제 메시지를 지우지 않도록 메시지가 있을 수 없는 과거로 정한다
    private static final LocalDateTime CUTOFF = LocalDateTime.of(2000, 1, 8, 4, 0);

    @Autowired
    private ChatMessageService chatMessageService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void deleteTestData() {
        jdbcTemplate.update("DELETE FROM chat_message WHERE member_id = ?", MEMBER_ID);
    }

    @Test
    void 기준_시각보다_먼저_보낸_메시지만_지운다() {
        // given
        saveMessage("지울 메시지", CUTOFF.minusSeconds(1));
        saveMessage("남길 메시지", CUTOFF);

        // when
        int deleted = chatMessageService.deleteMessagesCreatedBefore(CUTOFF);

        // then
        List<String> remaining = jdbcTemplate.queryForList(
                "SELECT content FROM chat_message WHERE member_id = ?", String.class, MEMBER_ID);
        assertThat(deleted).isEqualTo(1);
        assertThat(remaining).containsExactly("남길 메시지");
    }

    private void saveMessage(String content, LocalDateTime createdAt) {
        jdbcTemplate.update(
                "INSERT INTO chat_message (member_id, nickname, content, created_at, updated_at) VALUES (?, ?, ?, ?, ?)",
                MEMBER_ID,
                "배고픈 자바",
                content,
                createdAt,
                createdAt);
    }
}
