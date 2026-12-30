package grep.teum.domain.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.chat.dto.ChatRoomMessageChangedEvent;
import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatRoomMessageResponse;
import grep.teum.domain.chat.repository.ChatRoomMessageRepository;
import grep.teum.domain.chat.repository.ChatRoomRepository;
import grep.teum.domain.chat.service.ChatRoomService;
import grep.teum.domain.chat.service.ChatSanctionService;
import grep.teum.domain.friend.service.FriendService;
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
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

// 여러 트랜잭션이 겹쳐야 해서 @Transactional을 붙이지 않고 직접 지운다
@SpringBootTest
@RecordApplicationEvents
class ChatRoomMessageReportTest {

    private static final String HIDDEN_CONTENT = "가려진 메시지입니다";

    @Autowired
    private ReportService reportService;

    @Autowired
    private ChatRoomService chatRoomService;

    @Autowired
    private ChatSanctionService chatSanctionService;

    @Autowired
    private FriendService friendService;

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private ChatRoomRepository chatRoomRepository;

    @Autowired
    private ChatRoomMessageRepository chatRoomMessageRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ApplicationEvents events;

    private Long writerId;
    private Long reporterId;
    private Long strangerId;
    private Long roomId;
    private Long messageId;

    @BeforeEach
    void setUp() {
        writerId = saveMember("room-report-writer", "일대일신고당함", "ROOMREPW01");
        reporterId = saveMember("room-reporter", "일대일신고함", "ROOMREPR01");
        strangerId = saveMember("room-report-other", "일대일다른회원", "ROOMREPO01");
        friendService.createFriend(writerId, "ROOMREPR01");
        ChatRoomMessageResponse message = send(writerId, reporterId, "신고할 메시지");
        roomId = message.roomId();
        messageId = message.id();
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM chat_sanction WHERE member_id = ?", writerId);
        jdbcTemplate.update("DELETE FROM report WHERE reported_member_id = ?", writerId);
        jdbcTemplate.update("DELETE FROM chat_room_message WHERE chat_room_id = ?", roomId);
        jdbcTemplate.update("DELETE FROM chat_room WHERE id = ?", roomId);
        jdbcTemplate.update("DELETE FROM friend WHERE ? IN (low_member_id, high_member_id)", writerId);
        memberRepository.deleteAllById(List.of(writerId, reporterId, strangerId));
    }

    @Test
    void 상대가_보낸_메시지만_한_번_신고할_수_있고_검토하는_동안_그대로_보인다() {
        // when
        report(reporterId);

        // then
        assertThat(getMessage(reporterId).hidden()).isFalse();
        assertThat(getMessage(reporterId).content()).isEqualTo("신고할 메시지");
        assertError(() -> report(reporterId), ErrorCode.ALREADY_REPORTED_EXCEPTION);
        assertError(() -> report(writerId), ErrorCode.REPORT_NOT_ALLOWED_EXCEPTION);
        assertError(() -> report(strangerId), ErrorCode.CHAT_MESSAGE_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 나가서_보이지_않는_메시지는_신고할_수_없다() {
        // given
        chatRoomService.leaveRoomById(reporterId, roomId);

        // when & then
        assertError(() -> report(reporterId), ErrorCode.CHAT_MESSAGE_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 승인하면_두_사람에게_가려지고_보낸_회원이_채팅_경고를_받는다() {
        // given
        report(reporterId);

        // when
        reportService.handleReport(getReportId(), true);

        // then
        assertThat(getMessage(writerId).content()).isEqualTo(HIDDEN_CONTENT);
        assertThat(getMessage(reporterId).hidden()).isTrue();
        assertThat(chatSanctionService.getMySanction(writerId).type()).isEqualTo(SanctionType.WARNING);
        assertThat(events.stream(ChatRoomMessageChangedEvent.class))
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.message().content()).isEqualTo(HIDDEN_CONTENT);
                    assertThat(event.memberIds()).containsExactlyInAnyOrder(writerId, reporterId);
                });
    }

    @Test
    void 기각하면_그대로_보이고_제재가_없으며_신고_기록은_남는다() {
        // given
        report(reporterId);

        // when
        reportService.handleReport(getReportId(), false);

        // then
        assertThat(getMessage(reporterId).content()).isEqualTo("신고할 메시지");
        assertThat(chatSanctionService.getMySanction(writerId).count()).isZero();
        assertError(() -> report(reporterId), ErrorCode.ALREADY_REPORTED_EXCEPTION);
    }

    @Test
    void 두_사람이_모두_나가도_검토가_끝날_때까지_남고_끝나면_지워진다() {
        // given
        report(reporterId);

        // when & then
        chatRoomService.leaveRoomById(writerId, roomId);
        chatRoomService.leaveRoomById(reporterId, roomId);
        assertThat(chatRoomMessageRepository.existsById(messageId)).isTrue();
        assertThat(chatRoomService.getRooms(reporterId)).isEmpty();

        reportService.handleReport(getReportId(), false);
        assertThat(chatRoomMessageRepository.existsById(messageId)).isFalse();
        assertThat(chatRoomRepository.existsById(roomId)).isFalse();
    }

    @Test
    void 모두_나간_뒤_다시_대화하면_검토가_끝날_때_지난_메시지만_지워진다() {
        // given
        report(reporterId);
        chatRoomService.leaveRoomById(writerId, roomId);
        chatRoomService.leaveRoomById(reporterId, roomId);
        Long newMessageId = send(reporterId, writerId, "새 메시지").id();

        // when
        reportService.handleReport(getReportId(), true);

        // then
        assertThat(chatRoomMessageRepository.existsById(messageId)).isFalse();
        assertThat(chatRoomService.getRoomMessages(writerId, roomId, null).items())
                .extracting(ChatRoomMessageResponse::id)
                .containsExactly(newMessageId);
        assertThat(events.stream(ChatRoomMessageChangedEvent.class))
                .allSatisfy(event -> assertThat(event.memberIds()).isEmpty());
    }

    @Test
    void 탈퇴_유예가_끝나도_신고된_메시지만_남고_검토가_끝나면_신고와_제재까지_지워진다() {
        // given
        Long otherMessageId = send(writerId, reporterId, "신고하지 않은 메시지").id();
        report(reporterId);

        // when & then
        clearWriter();
        assertThat(chatRoomMessageRepository.existsById(otherMessageId)).isFalse();
        assertThat(chatRoomMessageRepository.existsById(messageId)).isTrue();
        Long reportId = getReportId();
        ReportResponse response =
                reportService.getPendingReports(reportId - 1).items().getFirst();
        assertThat(response.content()).isEqualTo("신고할 메시지");

        reportService.handleReport(reportId, true);
        assertThat(reportRepository.existsById(reportId)).isFalse();
        assertThat(chatRoomRepository.existsById(roomId)).isFalse();
        assertThat(chatSanctionService.getMySanction(writerId).count()).isZero();
    }

    @Test
    void 관리자는_신고된_메시지와_앞뒤_10개씩만_본다() {
        // given
        List<Long> messageIds = IntStream.range(0, 23)
                .mapToObj(i -> send(i % 2 == 0 ? writerId : reporterId, i % 2 == 0 ? reporterId : writerId, "메시지" + i)
                        .id())
                .toList();
        messageId = messageIds.get(12);
        report(reporterId);

        // when
        List<ChatRoomMessageResponse> messages = reportService.getReportedMessages(getReportId());

        // then
        assertThat(messages).extracting(ChatRoomMessageResponse::id).isEqualTo(messageIds.subList(2, 23));
        assertThat(messages.get(10).senderId()).isEqualTo(writerId);
        assertThat(messages.get(11).senderId()).isEqualTo(reporterId);
        assertThat(messages.get(11).receiverId()).isEqualTo(writerId);
    }

    @Test
    void 두_사람이_모두_나가도_검토_중에는_보이고_처리한_뒤에는_볼_수_없다() {
        // given
        report(reporterId);
        chatRoomService.leaveRoomById(writerId, roomId);
        chatRoomService.leaveRoomById(reporterId, roomId);
        Long reportId = getReportId();

        // when & then
        assertThat(reportService.getReportedMessages(reportId)).hasSize(1);
        reportService.handleReport(reportId, false);
        assertError(() -> reportService.getReportedMessages(reportId), ErrorCode.REPORT_ALREADY_HANDLED_EXCEPTION);
    }

    @RepeatedTest(5)
    void 신고와_나가기가_겹쳐도_신고된_메시지는_남는다() throws Exception {
        // given
        chatRoomService.leaveRoomById(writerId, roomId);

        // when
        List<Future<Boolean>> results;
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            results = executor.invokeAll(List.<Callable<Boolean>>of(
                    () -> {
                        try {
                            report(reporterId);
                            return true;
                        } catch (BusinessException exception) {
                            return false;
                        }
                    },
                    () -> {
                        chatRoomService.leaveRoomById(reporterId, roomId);
                        return true;
                    }));
        }

        // then
        assertThat(results).allMatch(result -> result.state() == Future.State.SUCCESS);
        assertThat(chatRoomMessageRepository.existsById(messageId))
                .isEqualTo(results.getFirst().get());
    }

    private void clearWriter() {
        transactionTemplate.executeWithoutResult(status -> {
            Member writer = memberRepository.findById(writerId).orElseThrow();
            writer.withdraw(LocalDateTime.now());
            writer.clearPersonalInfo();
            eventPublisher.publishEvent(new MembersClearedEvent(List.of(writerId)));
        });
    }

    private Long saveMember(String email, String nickname, String code) {
        return memberRepository
                .save(Member.createByEmail(email + "@test.com", "pw", nickname, code))
                .getId();
    }

    private ChatRoomMessageResponse send(Long senderId, Long receiverId, String content) {
        ChatMessageRequest request = new ChatMessageRequest();
        ReflectionTestUtils.setField(request, "content", content);
        return chatRoomService.createMessage(senderId, receiverId, request);
    }

    private void report(Long memberId) {
        ReportRequest request = new ReportRequest();
        ReflectionTestUtils.setField(request, "targetType", ReportTargetType.CHAT_ROOM_MESSAGE);
        ReflectionTestUtils.setField(request, "targetId", messageId);
        ReflectionTestUtils.setField(request, "reason", ReportReason.ABUSE);
        reportService.createReport(memberId, request);
    }

    private Long getReportId() {
        return reportRepository.findAll().stream()
                .filter(report -> report.getReportedMemberId().equals(writerId))
                .map(Report::getId)
                .findFirst()
                .orElseThrow();
    }

    private ChatRoomMessageResponse getMessage(Long memberId) {
        return chatRoomService.getRoomMessages(memberId, roomId, null).items().getLast();
    }

    private void assertError(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(errorCode));
    }
}
