package com.readme.domain.member;

import com.readme.domain.member.dto.AvailabilityResponse;
import com.readme.domain.member.dto.EmailCheckRequest;
import com.readme.domain.member.dto.LoginRequest;
import com.readme.domain.member.dto.LoginResponse;
import com.readme.domain.member.dto.LoginResult;
import com.readme.domain.member.dto.MemberResponse;
import com.readme.domain.member.dto.NicknameCheckRequest;
import com.readme.domain.member.dto.SignupRequest;
import com.readme.global.security.RefreshTokenCookie;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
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
public class AuthController {

    private final MemberService memberService;
    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;

    @Operation(summary = "이메일 회원가입")
    @SecurityRequirements
    @PostMapping("/signup")
    public ResponseEntity<MemberResponse> signup(@Valid @RequestBody SignupRequest request) {
        MemberResponse response = memberService.createMember(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "이메일 중복 확인", description = "가입 화면 안내용. 가입 API도 다시 검사한다")
    @SecurityRequirements
    @GetMapping("/check-email")
    public ResponseEntity<AvailabilityResponse> checkEmail(@Valid @ModelAttribute EmailCheckRequest request) {
        return ResponseEntity.ok(memberService.checkEmail(request.getEmail()));
    }

    @Operation(summary = "닉네임 중복 확인", description = "가입 화면 안내용. 가입 API도 다시 검사한다")
    @SecurityRequirements
    @GetMapping("/check-nickname")
    public ResponseEntity<AvailabilityResponse> checkNickname(@Valid @ModelAttribute NicknameCheckRequest request) {
        return ResponseEntity.ok(memberService.checkNickname(request.getNickname()));
    }

    @Operation(summary = "이메일 로그인", description = "Access Token은 응답 본문, Refresh Token은 HttpOnly 쿠키로 내려간다")
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshTokenCookie.create(result.refreshToken()).toString())
                .body(new LoginResponse(result.accessToken()));
    }

    @Operation(
            summary = "탈퇴 계정 복구",
            description = "탈퇴 후 2주 안이면 복구하고 바로 로그인한다. 로그인이 403 MEMBER_WITHDRAWN_EXCEPTION일 때 부른다")
    @SecurityRequirements
    @PostMapping("/restore")
    public ResponseEntity<LoginResponse> restore(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authService.restore(request);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshTokenCookie.create(result.refreshToken()).toString())
                .body(new LoginResponse(result.accessToken()));
    }

    @Operation(summary = "토큰 재발급", description = "Refresh Token 쿠키로 새 Access Token을 받는다. Refresh Token도 새로 바뀐다")
    @SecurityRequirements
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

    @Operation(summary = "로그아웃", description = "Refresh Token을 지우고 쿠키를 만료시킨다. 쿠키가 없어도 204")
    @SecurityRequirements
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString())
                .build();
    }
}
