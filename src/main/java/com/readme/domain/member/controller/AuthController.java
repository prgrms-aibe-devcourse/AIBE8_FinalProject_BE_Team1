package com.readme.domain.member.controller;

import com.readme.domain.member.dto.LoginResult;
import com.readme.domain.member.dto.request.EmailCheckRequest;
import com.readme.domain.member.dto.request.LoginRequest;
import com.readme.domain.member.dto.request.NicknameCheckRequest;
import com.readme.domain.member.dto.request.SignupRequest;
import com.readme.domain.member.dto.response.AvailabilityResponse;
import com.readme.domain.member.dto.response.LoginResponse;
import com.readme.domain.member.dto.response.MemberResponse;
import com.readme.domain.member.service.AuthService;
import com.readme.domain.member.service.MemberService;
import com.readme.global.security.RefreshTokenCookie;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/auth")
public class AuthController implements AuthControllerDocs {

    private final MemberService memberService;
    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;

    @Override
    @PostMapping("/signup")
    public ResponseEntity<MemberResponse> signup(@Valid @RequestBody SignupRequest request) {
        MemberResponse response = memberService.createMember(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Override
    @GetMapping("/check-email")
    public ResponseEntity<AvailabilityResponse> checkEmail(@Valid @ModelAttribute EmailCheckRequest request) {
        return ResponseEntity.ok(memberService.checkEmail(request.getEmail()));
    }

    @Override
    @GetMapping("/check-nickname")
    public ResponseEntity<AvailabilityResponse> checkNickname(@Valid @ModelAttribute NicknameCheckRequest request) {
        return ResponseEntity.ok(memberService.checkNickname(request.getNickname()));
    }

    @Override
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshTokenCookie.create(result.refreshToken()).toString())
                .body(new LoginResponse(result.accessToken()));
    }

    @Override
    @PostMapping("/restore")
    public ResponseEntity<LoginResponse> restore(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authService.restore(request);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshTokenCookie.create(result.refreshToken()).toString())
                .body(new LoginResponse(result.accessToken()));
    }

    @Override
    @PostMapping("/reissue")
    public ResponseEntity<LoginResponse> reissue(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        LoginResult result = authService.reissue(refreshToken);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshTokenCookie.create(result.refreshToken()).toString())
                .body(new LoginResponse(result.accessToken()));
    }

    @Override
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
                .build();
    }
}
