package grep.teum.domain.game.arcade.controller;

import grep.teum.domain.game.arcade.dto.request.ArcadeRecordRequest;
import grep.teum.domain.game.arcade.dto.response.ArcadeRecordResponse;
import grep.teum.domain.game.arcade.dto.response.ArcadeRecordSaveResponse;
import grep.teum.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import org.springframework.http.ResponseEntity;

/**
 * ArcadeRecordController의 Swagger 문서. 컨트롤러에는 HTTP 처리만 남긴다.
 */
public interface ArcadeRecordControllerDocs {

    @Operation(
            summary = "내 미니게임 기록",
            description = "HTTP 상태 코드·포트 번호 퀴즈와 지뢰찾기 난이도별 내 기록. 모든 게임이 순서대로 오고, "
                    + "끝낸 판이 없는 게임은 playCount 0에 best로 시작하는 값이 null. "
                    + "maxScore는 한 판의 최고 점수(퀴즈는 문제 수, 지뢰찾기는 지뢰가 없는 칸 수)")
    ResponseEntity<List<ArcadeRecordResponse>> getMyRecords(LoginMember loginMember);

    @Operation(
            summary = "미니게임 한 판 기록",
            description = "끝낸 판의 점수(퀴즈는 맞힌 문제 수, 지뢰찾기는 연 칸 수)와 걸린 시간(ms)을 남긴다. "
                    + "점수가 높을수록, 같으면 빠를수록 좋은 기록이고, 최고 기록보다 좋으면 바꾸고 newBest가 true. "
                    + "지뢰찾기는 점수가 maxScore면 깬 판이다. 점수가 0~maxScore를 벗어나면 400 ARCADE_SCORE_OUT_OF_RANGE_EXCEPTION")
    ResponseEntity<ArcadeRecordSaveResponse> saveRecord(LoginMember loginMember, ArcadeRecordRequest request);
}
