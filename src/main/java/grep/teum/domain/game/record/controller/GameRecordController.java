package grep.teum.domain.game.record.controller;

import grep.teum.domain.game.record.dto.response.FriendOmokRecordResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.global.security.LoginMember;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/games/records")
public class GameRecordController implements GameRecordControllerDocs {

    private final GameRecordService gameRecordService;

    @Override
    @GetMapping("/me")
    public ResponseEntity<MyGameRecordResponse> getMyRecord(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(gameRecordService.getMyRecord(loginMember.memberId()));
    }

    @Override
    @GetMapping("/friends")
    public ResponseEntity<List<FriendOmokRecordResponse>> getFriendRecords(
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(gameRecordService.getFriendRecords(loginMember.memberId()));
    }

    @Override
    @GetMapping("/ranking")
    public ResponseEntity<OmokRankingResponse> getRanking(
            @RequestParam(required = false) String nickname, @RequestParam(defaultValue = "0") int page) {
        return ResponseEntity.ok(gameRecordService.getRanking(nickname, page));
    }
}
