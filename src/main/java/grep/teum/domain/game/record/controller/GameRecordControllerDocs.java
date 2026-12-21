package grep.teum.domain.game.record.controller;

import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

/**
 * GameRecordController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface GameRecordControllerDocs {

    @Operation(summary = "내 오목 전적", description = "내 닉네임, 승·패·무와 최근 5판(최근 것부터). 탈퇴한 상대는 opponentNickname이 null")
    ResponseEntity<MyGameRecordResponse> getMyRecord(LoginMember loginMember);
}
