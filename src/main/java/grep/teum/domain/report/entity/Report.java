package grep.teum.domain.report.entity;

import grep.teum.domain.chat.entity.ChatMessage;
import grep.teum.domain.chat.entity.ChatRoomMessage;
import grep.teum.domain.community.entity.Comment;
import grep.teum.domain.community.entity.Post;
import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.enums.ReportStatus;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 글이나 댓글을 신고한 기록. 제목과 내용은 신고한 순간의 것이라, 작성자가 고치거나 지워도 바뀌지 않는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long reporterId;

    @Column(nullable = false)
    private Long reportedMemberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private ReportTargetType targetType;

    @Column(nullable = false)
    private Long targetId;

    // 댓글이나 채팅 메시지면 null이다
    @Column(length = 100)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private ReportReason reason;

    // ReportRepository.handlePending만 바꾼다
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(20)")
    private ReportStatus status = ReportStatus.PENDING;

    private Report(
            Long reporterId,
            Long reportedMemberId,
            ReportTargetType targetType,
            Long targetId,
            String title,
            String content,
            ReportReason reason) {
        this.reporterId = reporterId;
        this.reportedMemberId = reportedMemberId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.title = title;
        this.content = content;
        this.reason = reason;
    }

    public static Report ofPost(Long reporterId, Post post, ReportReason reason) {
        return new Report(
                reporterId,
                post.getMemberId(),
                ReportTargetType.POST,
                post.getId(),
                post.getTitle(),
                post.getContent(),
                reason);
    }

    public static Report ofComment(Long reporterId, Comment comment, ReportReason reason) {
        return new Report(
                reporterId,
                comment.getMemberId(),
                ReportTargetType.COMMENT,
                comment.getId(),
                null,
                comment.getContent(),
                reason);
    }

    public static Report ofChatMessage(Long reporterId, ChatMessage message, ReportReason reason) {
        return new Report(
                reporterId,
                message.getMemberId(),
                ReportTargetType.CHAT_MESSAGE,
                message.getId(),
                null,
                message.getContent(),
                reason);
    }

    public static Report ofChatRoomMessage(Long reporterId, ChatRoomMessage message, ReportReason reason) {
        return new Report(
                reporterId,
                message.getSenderId(),
                ReportTargetType.CHAT_ROOM_MESSAGE,
                message.getId(),
                null,
                message.getContent(),
                reason);
    }

    public boolean isSameTarget(Report other) {
        return targetType == other.targetType && targetId.equals(other.targetId);
    }
}
