package com.readme.domain.member.controller;

import com.readme.domain.member.dto.request.NicknameChangeRequest;
import com.readme.domain.member.dto.request.PasswordChangeRequest;
import com.readme.domain.member.dto.request.WithdrawRequest;
import com.readme.domain.member.dto.response.MemberResponse;
import com.readme.domain.member.service.MemberService;
import com.readme.global.security.LoginMember;
import com.readme.global.security.RefreshTokenCookie;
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
public class MemberController implements MemberControllerDocs {

    private final MemberService memberService;
    private final RefreshTokenCookie refreshTokenCookie;

    @Override
    @PatchMapping("/me/nickname")
    public ResponseEntity<MemberResponse> changeNickname(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody NicknameChangeRequest request) {
        MemberResponse response = memberService.changeNickname(loginMember.memberId(), request.getNickname());
        return ResponseEntity.ok(response);
    }

    @Override
    @PatchMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal LoginMember loginMember, @Valid @RequestBody PasswordChangeRequest request) {
        memberService.changePassword(loginMember.memberId(), request.getCurrentPassword(), request.getNewPassword());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
                .build();
    }

    @Override
    @DeleteMapping("/me")
    public ResponseEntity<Void> withdraw(
            @AuthenticationPrincipal LoginMember loginMember, @RequestBody(required = false) WithdrawRequest request) {
        memberService.withdraw(loginMember.memberId(), request == null ? null : request.getPassword());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
                .build();
    }

    @Override
    @GetMapping("/me")
    public ResponseEntity<MemberResponse> getMyInfo(@AuthenticationPrincipal LoginMember loginMember) {
        MemberResponse response = memberService.getMyInfo(loginMember.memberId());
        return ResponseEntity.ok(response);
    }
}
