package grep.teum.domain.friend.controller;

import grep.teum.domain.friend.dto.request.FriendCreateRequest;
import grep.teum.domain.friend.dto.response.FriendProfileResponse;
import grep.teum.domain.friend.dto.response.FriendResponse;
import grep.teum.domain.friend.service.FriendService;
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
@RequestMapping("/api/friends")
public class FriendController implements FriendControllerDocs {

    private final FriendService friendService;

    @Override
    @GetMapping
    public ResponseEntity<List<FriendResponse>> getFriends(@AuthenticationPrincipal LoginMember loginMember) {
        return ResponseEntity.ok(friendService.getFriends(loginMember.memberId()));
    }

    @Override
    @GetMapping("/codes/{friendCode}")
    public ResponseEntity<FriendProfileResponse> getFriendProfile(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable String friendCode) {
        return ResponseEntity.ok(friendService.getFriendProfile(loginMember.memberId(), friendCode));
    }

    @Override
    @PostMapping
    public ResponseEntity<Void> createFriend(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody FriendCreateRequest request) {
        friendService.createFriend(loginMember.memberId(), request.getFriendCode());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Override
    @DeleteMapping("/{memberId}")
    public ResponseEntity<Void> deleteFriend(
            @AuthenticationPrincipal LoginMember loginMember, @PathVariable Long memberId) {
        friendService.deleteFriend(loginMember.memberId(), memberId);
        return ResponseEntity.noContent().build();
    }
}
