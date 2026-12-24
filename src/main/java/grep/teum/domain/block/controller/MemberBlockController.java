package grep.teum.domain.block.controller;

import grep.teum.domain.block.dto.request.MemberBlockRequest;
import grep.teum.domain.block.dto.response.BlockedMemberResponse;
import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.global.security.LoginMember;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/blocks")
public class MemberBlockController implements MemberBlockControllerDocs {

    private final MemberBlockService memberBlockService;

    @Override
    @GetMapping
    public ResponseEntity<List<BlockedMemberResponse>> getBlockedMembers(
            @AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(memberBlockService.getBlockedMembers(loginMember.memberId()));
    }

    @Override
    @PostMapping
    public ResponseEntity<Void> createBlock(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody MemberBlockRequest request) {
        boolean created = memberBlockService.createBlock(loginMember.memberId(), request.getMemberId());
        return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK)
                .build();
    }

    @Override
    @DeleteMapping("/{memberId}")
    public ResponseEntity<Void> deleteBlock(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId) {
        memberBlockService.deleteBlock(loginMember.memberId(), memberId);
        return ResponseEntity.noContent().build();
    }
}
