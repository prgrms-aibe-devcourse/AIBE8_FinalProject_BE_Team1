package grep.teum.domain.chat.controller;

import grep.teum.domain.chat.dto.request.ChatMessageRequest;
import grep.teum.domain.chat.dto.response.ChatMessageResponse;
import grep.teum.domain.chat.dto.response.ChatNicknameResponse;
import grep.teum.domain.report.dto.response.SanctionResponse;
import grep.teum.global.response.CursorResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

public interface ChatControllerDocs {

    @Operation(
            summary = "익명 전체 채팅 메시지 목록",
            description =
                    "최신 메시지부터 50개씩 준다. 한 페이지 안에서는 오래된 메시지가 먼저 온다. hidden이 true면 신고로 가린 메시지라서 content에 안내 문구가 들어간다. 로그인하고 조회하면 내가 쓴 메시지는 mine이 true다")
    @SecurityRequirements
    ResponseEntity<CursorResponse<ChatMessageResponse>> getMessages(
            LoginMember loginMember, @Parameter(description = "첫 페이지는 비운다. 이전 메시지는 응답의 nextCursor") Long cursor);

    @Operation(
            summary = "익명 전체 채팅 메시지 보내기",
            description =
                    "공백만 있거나 300자를 넘으면 400을 준다. 5초 안에 6번째 메시지를 보내면 429 CHAT_MESSAGE_TOO_FREQUENT_EXCEPTION을 준다. 채팅이 금지된 동안에는 403 CHAT_SUSPENDED_EXCEPTION과 errors.suspendedUntil을 준다")
    ResponseEntity<ChatMessageResponse> createMessage(LoginMember loginMember, ChatMessageRequest request);

    @Operation(summary = "내 오늘 익명 이름", description = "오늘 메시지를 보내지 않았어도 이름을 준다. 이름은 한국 시간 0시마다 바뀐다")
    ResponseEntity<ChatNicknameResponse> getMyNickname(LoginMember loginMember);

    @Operation(
            summary = "내 채팅 제재 상태",
            description = "가려진 메시지 수와 마지막 제재를 준다. 받은 적이 없으면 count가 0이고 나머지는 null이다. suspendedUntil은 채팅이 금지된 동안만 값이 있다")
    ResponseEntity<SanctionResponse> getMySanction(LoginMember loginMember);
}
