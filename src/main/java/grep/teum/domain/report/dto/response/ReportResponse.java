package grep.teum.domain.report.dto.response;

import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.community.dto.response.PostImageResponse;
import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.domain.report.enums.SanctionType;
import java.time.LocalDateTime;
import java.util.List;

// 같은 글이나 댓글이나 채팅 메시지에 들어온 신고를 하나로 묶은 것. title은 글이 아니면 null이다
// title과 content는 신고한 순간의 것이고, images는 지금 글에 붙어 있는 사진이다. nextSanction은 승인하면 작성자가 받을 제재고, 채팅 메시지면 null이다
public record ReportResponse(
        Long reportId,
        ReportTargetType targetType,
        Long targetId,
        AuthorResponse author,
        String title,
        String content,
        List<PostImageResponse> images,
        List<ReportReason> reasons,
        int reportCount,
        SanctionType nextSanction,
        LocalDateTime createdAt) {}
