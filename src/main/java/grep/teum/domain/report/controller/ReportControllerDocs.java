package grep.teum.domain.report.controller;

import grep.teum.domain.report.dto.request.ReportRequest;
import grep.teum.domain.report.dto.response.SanctionResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

public interface ReportControllerDocs {

    @Operation(
            summary = "글·댓글·채팅 메시지 신고",
            description =
                    "신고한 순간의 내용을 저장한다. 같은 대상은 한 번만 신고할 수 있어서 다시 하면 409 ALREADY_REPORTED_EXCEPTION, 내가 쓴 것이나 공지면 400 REPORT_NOT_ALLOWED_EXCEPTION을 준다. 서로 다른 회원 3명(익명 전체 채팅은 5명)이 신고하면 자동으로 가려진다. "
                            + "1:1 메시지(CHAT_ROOM_MESSAGE)는 상대가 보낸 것만 신고할 수 있고 관리자가 승인해야 가려진다")
    ResponseEntity<Void> createReport(LoginMember loginMember, ReportRequest request);

    @Operation(
            summary = "내 제재 상태",
            description = "받은 제재 수와 마지막 제재를 준다. 받은 적이 없으면 count가 0이고 나머지는 null이다. suspendedUntil은 글쓰기가 정지된 동안만 값이 있다")
    ResponseEntity<SanctionResponse> getMySanction(LoginMember loginMember);
}
