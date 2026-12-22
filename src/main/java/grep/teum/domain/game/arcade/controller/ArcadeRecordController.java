package grep.teum.domain.game.arcade.controller;

import grep.teum.domain.game.arcade.dto.request.ArcadeRecordRequest;
import grep.teum.domain.game.arcade.dto.response.ArcadeRecordResponse;
import grep.teum.domain.game.arcade.dto.response.ArcadeRecordSaveResponse;
import grep.teum.domain.game.arcade.service.ArcadeRecordService;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/games/arcade/records")
public class ArcadeRecordController implements ArcadeRecordControllerDocs {

    private final ArcadeRecordService arcadeRecordService;

    @Override
    @GetMapping("/me")
    public ResponseEntity<List<ArcadeRecordResponse>> getMyRecords(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(arcadeRecordService.getMyRecords(loginMember.memberId()));
    }

    @Override
    @PostMapping
    public ResponseEntity<ArcadeRecordSaveResponse> saveRecord(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody ArcadeRecordRequest request) {
        return ResponseEntity.ok(arcadeRecordService.saveRecord(loginMember.memberId(), request));
    }
}
