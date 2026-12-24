package grep.teum.domain.game.record.controller;

import grep.teum.domain.game.record.dto.response.FriendOmokRecordResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * GameRecordController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 *
 * <p>매개변수 검증(@PositiveOrZero 등)도 여기에 둔다. 구현 메서드가 제약을 다시 붙이면 Bean Validation이 거부한다.
 */
public interface GameRecordControllerDocs {

    @Operation(
            summary = "내 오목 전적",
            description = "내 닉네임, 점수·티어, 승·패·무, 지금 연승·최고 연승과 최근 5판(최근 것부터). "
                    + "탈퇴한 상대는 opponentNickname이 null. "
                    + "점수는 1000점에서 시작해 승 +20, 패 -15(0 밑으로 안 내려감), 무 0. "
                    + "티어: INTERN ~999, JUNIOR 1000~, MID 1200~, SENIOR 1400~, STAFF 1600~, PRINCIPAL 1800~")
    ResponseEntity<MyGameRecordResponse> getMyRecord(LoginMember loginMember);

    @Operation(
            summary = "친구와의 오목 상대 전적",
            description =
                    "친구 대국을 한 번이라도 둔 상대마다 승·패·무(나 기준). 둔 적 없는 친구는 목록에 없다. " + "친구 대국은 점수·전체 전적·랭킹·최근 5판에 들어가지 않는다")
    ResponseEntity<List<FriendOmokRecordResponse>> getFriendRecords(LoginMember loginMember);

    @Operation(
            summary = "오목 랭킹",
            description = "점수 > 승 수 > 승률 > 지금 승 수에 먼저 오른 사람 순, 한 쪽에 20명. 점수로 정한 티어와 지금 연승을 함께 준다. "
                    + "nickname을 주면 닉네임에 그 글자가 들어간 회원만 전체 순위 그대로 보여 준다. 탈퇴한 회원은 랭킹에서 빠진다")
    ResponseEntity<OmokRankingResponse> getRanking(
            @Parameter(description = "닉네임 검색어 (일부만 써도 된다)") String nickname,
            @Parameter(description = "쪽 번호, 0부터") @PositiveOrZero int page);
}
