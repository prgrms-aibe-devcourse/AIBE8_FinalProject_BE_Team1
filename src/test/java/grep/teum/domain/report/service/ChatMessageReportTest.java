package grep.teum.domain.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.entity.ChatMessage;
import grep.teum.domain.chat.listener.ChatMemberListener;
import grep.teum.domain.chat.repository.ChatMessageRepository;
import grep.teum.domain.chat.service.ChatMessageService;
import grep.teum.domain.chat.service.ChatRoomService;
import grep.teum.domain.chat.service.ChatSanctionService;
import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.domain.report.dto.request.ReportRequest;
import grep.teum.domain.report.dto.response.ReportResponse;
import grep.teum.domain.report.entity.Report;
import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.domain.report.enums.SanctionType;
import grep.teum.domain.report.repository.ReportRepository;
import grep.teum.domain.report.repository.SanctionRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

// 여러 트랜잭션이 겹쳐야 해서 @Transactional을 붙이지 않고 직접 지운다
@SpringBootTest
class ChatMessageReportTest {

    private static final int HIDE_COUNT = 5;
    private static final String HIDDEN_CONTENT = "가려진 메시지입니다";
    // 로컬 DB의 실제 메시지를 지우지 않도록 메시지가 있을 수 없는 과거로 정한다
    private static final LocalDateTime CUTOFF = LocalDateTime.of(2000, 1, 8, 4, 0);

    @Autowired
    private ReportService reportService;

    @Autowired
    private ChatMessageService chatMessageService;

    @Autowired
    private ChatRoomService chatRoomService;

    @Autowired
    private ChatSanctionService chatSanctionService;

    @Autowired
    private ChatMemberListener chatMemberListener;

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private SanctionRepository sanctionRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long writerId;
    private List<Long> reporterIds;
    private Long messageId;

    @BeforeEach
    void setUp() {
        writerId = saveMember("chat-report-writer", "채팅신고당함", "CHATREPW01");
        reporterIds = IntStream.range(0, HIDE_COUNT)
                .mapToObj(i -> saveMember("chat-reporter" + i, "채팅신고함" + i, "CHATREPR0" + i))
                .toList();
        messageId = chatMessageRepository
                .save(new ChatMessage(writerId, "배고픈 자바", "신고할 메시지"))
                .getId();
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM sanction WHERE member_id = ?", writerId);
        jdbcTemplate.update("DELETE FROM chat_sanction WHERE member_id = ?", writerId);
        jdbcTemplate.update("DELETE FROM chat_nickname WHERE member_id = ?", writerId);
        jdbcTemplate.update("DELETE FROM report WHERE reported_member_id = ?", writerId);
        jdbcTemplate.update("DELETE FROM chat_message WHERE member_id = ?", writerId);
        memberRepository.deleteAllById(reporterIds);
        memberRepository.deleteById(writerId);
    }

    @Test
    void 다섯_명째_신고에_내용이_가려지고_더_신고할_수_없다() {
        // given
        reporterIds.subList(0, HIDE_COUNT - 1).forEach(this::report);
        assertThat(getMessage().content()).isEqualTo("신고할 메시지");
        assertError(() -> report(reporterIds.getFirst()), ErrorCode.ALREADY_REPORTED_EXCEPTION);
        assertError(() -> report(writerId), ErrorCode.REPORT_NOT_ALLOWED_EXCEPTION);

        // when
        report(reporterIds.getLast());

        // then
        assertThat(getMessage().hidden()).isTrue();
        assertThat(getMessage().content()).isEqualTo(HIDDEN_CONTENT);
        assertError(() -> report(reporterIds.getLast()), ErrorCode.CHAT_MESSAGE_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 다섯_명이_동시에_신고해도_가려진다() throws Exception {
        // when
        List<Future<Boolean>> results;
        try (ExecutorService executor = Executors.newFixedThreadPool(HIDE_COUNT)) {
            results = executor.invokeAll(reporterIds.stream()
                    .<Callable<Boolean>>map(reporterId -> () -> {
                        report(reporterId);
                        return true;
                    })
                    .toList());
        }

        // then
        assertThat(results).allMatch(result -> result.state() == Future.State.SUCCESS);
        assertThat(getMessage().hidden()).isTrue();
    }

    @Test
    void 관리자가_기각하면_다시_보인다() {
        // given
        reporterIds.forEach(this::report);

        // when
        reportService.handleReport(getReportId(), false);

        // then
        assertThat(getMessage().hidden()).isFalse();
        assertThat(getMessage().content()).isEqualTo("신고할 메시지");
    }

    @Test
    void 관리자는_신고한_내용을_보고_승인하면_가려지지만_게시판_제재는_없다() {
        // given
        report(reporterIds.getFirst());
        Long reportId = getReportId();
        ReportResponse response =
                reportService.getPendingReports(reportId - 1).items().getFirst();
        assertThat(response.targetType()).isEqualTo(ReportTargetType.CHAT_MESSAGE);
        assertThat(response.content()).isEqualTo("신고할 메시지");
        assertThat(response.nextSanction()).isNull();

        // when
        reportService.handleReport(reportId, true);

        // then
        assertThat(getMessage().hidden()).isTrue();
        assertThat(sanctionRepository.countByMemberId(writerId)).isZero();
    }

    @Test
    void 확인하지_않은_신고가_있으면_보관_기간이_지나도_남고_확인하면_지워진다() {
        // given
        jdbcTemplate.update("UPDATE chat_message SET created_at = ? WHERE id = ?", CUTOFF.minusSeconds(1), messageId);
        report(reporterIds.getFirst());

        // when & then
        chatMessageService.deleteMessagesCreatedBefore(CUTOFF);
        assertThat(chatMessageRepository.existsById(messageId)).isTrue();

        reportService.handleReport(getReportId(), false);
        assertThat(chatMessageRepository.existsById(messageId)).isFalse();
    }

    @Test
    void 두_번_가려지면_전체_채팅과_일대일_모두_보낼_수_없고_하나를_기각하면_풀린다() {
        // given
        reporterIds.forEach(this::report);
        Long firstReportId = getReportId();
        assertThat(chatSanctionService.getMySanction(writerId).type()).isEqualTo(SanctionType.WARNING);
        chatMessageService.createMessage(writerId, toMessage());
        messageId = chatMessageRepository
                .save(new ChatMessage(writerId, "배고픈 자바", "두 번째 메시지"))
                .getId();

        // when
        reporterIds.forEach(this::report);

        // then
        assertError(() -> chatMessageService.createMessage(writerId, toMessage()), ErrorCode.CHAT_SUSPENDED_EXCEPTION);
        assertError(
                () -> chatRoomService.createMessage(writerId, reporterIds.getFirst(), toMessage()),
                ErrorCode.CHAT_SUSPENDED_EXCEPTION);

        reportService.handleReport(firstReportId, false);
        assertThat(chatSanctionService.getMySanction(writerId).type()).isEqualTo(SanctionType.WARNING);
        chatMessageService.createMessage(writerId, toMessage());
    }

    @Test
    void 자동으로_가려진_메시지를_승인해도_제재는_하나다() {
        // given
        reporterIds.forEach(this::report);

        // when
        reportService.handleReport(getReportId(), true);

        // then
        assertThat(chatSanctionService.getMySanction(writerId).count()).isEqualTo(1);
    }

    @Test
    void 탈퇴_정리_때_채팅_제재를_지운다() {
        // given
        reporterIds.forEach(this::report);

        // when
        chatMemberListener.handle(new MembersClearedEvent(List.of(writerId)));

        // then
        assertThat(chatSanctionService.getMySanction(writerId).count()).isZero();
    }

    private ChatMessageRequest toMessage() {
        ChatMessageRequest request = new ChatMessageRequest();
        ReflectionTestUtils.setField(request, "content", "안녕하세요");
        return request;
    }

    private Long saveMember(String email, String nickname, String code) {
        return memberRepository
                .save(Member.createByEmail(email + "@test.com", "pw", nickname, code))
                .getId();
    }

    private void report(Long reporterId) {
        ReportRequest request = new ReportRequest();
        ReflectionTestUtils.setField(request, "targetType", ReportTargetType.CHAT_MESSAGE);
        ReflectionTestUtils.setField(request, "targetId", messageId);
        ReflectionTestUtils.setField(request, "reason", ReportReason.ABUSE);
        reportService.createReport(reporterId, request);
    }

    private Long getReportId() {
        return reportRepository.findAll().stream()
                .filter(report -> report.getReportedMemberId().equals(writerId))
                .map(Report::getId)
                .findFirst()
                .orElseThrow();
    }

    private ChatMessageResponse getMessage() {
        return chatMessageService.getMessages(null, messageId + 1).items().getLast();
    }

    private void assertError(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(errorCode));
    }
}
