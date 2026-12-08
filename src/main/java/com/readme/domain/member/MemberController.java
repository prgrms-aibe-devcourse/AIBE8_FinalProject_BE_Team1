package com.readme.domain.member;

import com.readme.domain.member.dto.MemberResponse;
import com.readme.domain.member.dto.NicknameChangeRequest;
import com.readme.domain.member.dto.PasswordChangeRequest;
import com.readme.domain.member.dto.WithdrawRequest;
import com.readme.global.security.LoginMember;
import com.readme.global.security.RefreshTokenCookie;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService memberService;
    private final RefreshTokenCookie refreshTokenCookie;

    @Operation(summary = "닉네임 변경", description = "일주일에 한 번. 가입 후 첫 변경은 바로 가능")
    @PatchMapping("/me/nickname")
    public ResponseEntity<MemberResponse> changeNickname(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody NicknameChangeRequest request) {
        MemberResponse response = memberService.changeNickname(loginMember.memberId(), request.getNickname());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "비밀번호 변경", description = "바꾸면 모든 기기에서 로그아웃된다")
    @PatchMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody PasswordChangeRequest request) {
        memberService.changePassword(loginMember.memberId(), request.getCurrentPassword(), request.getNewPassword());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
                .build();
    }

    @Operation(summary = "회원 탈퇴", description = "이메일 가입 회원은 비밀번호를 보낸다. 모든 기기에서 로그아웃된다")
    @DeleteMapping("/me")
    public ResponseEntity<Void> withdraw(
            @AuthenticationPrincipal LoginMember loginMember, @RequestBody(required = false) WithdrawRequest request) {
        memberService.withdraw(loginMember.memberId(), request == null ? null : request.getPassword());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
                .build();
    }

    @Operation(summary = "내 정보 조회")
    @GetMapping("/me")
    public ResponseEntity<MemberResponse> getMyInfo(@AuthenticationPrincipal LoginMember loginMember) {
        MemberResponse response = memberService.getMyInfo(loginMember.memberId());
        return ResponseEntity.ok(response);
    }
}
