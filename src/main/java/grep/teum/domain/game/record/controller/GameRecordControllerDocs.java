package grep.teum.domain.game.record.controller;

import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.ResponseEntity;

/**
 * GameRecordController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 *
 * <p>매개변수 검증(@PositiveOrZero 등)도 여기에 둔다. 구현 메서드가 제약을 다시 붙이면 Bean Validation이 거부한다.
 */
public interface GameRecordControllerDocs {

    @Operation(summary = "내 오목 전적", description = "내 닉네임, 승·패·무와 최근 5판(최근 것부터). 탈퇴한 상대는 opponentNickname이 null")
    ResponseEntity<MyGameRecordResponse> getMyRecord(LoginMember loginMember);

    @Operation(
            summary = "오목 랭킹",
            description = "승 수 > 승률 > 지금 승 수에 먼저 오른 사람 순, 한 쪽에 20명. "
                    + "nickname을 주면 닉네임에 그 글자가 들어간 회원만 전체 순위 그대로 보여 준다. 탈퇴한 회원은 nickname이 null")
    ResponseEntity<OmokRankingResponse> getRanking(
            @Parameter(description = "닉네임 검색어 (일부만 써도 된다)") String nickname,
            @Parameter(description = "쪽 번호, 0부터") @PositiveOrZero int page);
}
