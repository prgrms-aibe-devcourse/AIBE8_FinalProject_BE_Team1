package com.readme.domain.member.controller;

import com.readme.domain.member.dto.request.EmailCheckRequest;
import com.readme.domain.member.dto.request.LoginRequest;
import com.readme.domain.member.dto.request.NicknameCheckRequest;
import com.readme.domain.member.dto.request.SignupRequest;
import com.readme.domain.member.dto.response.AvailabilityResponse;
import com.readme.domain.member.dto.response.LoginResponse;
import com.readme.domain.member.dto.response.MemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import org.springframework.http.ResponseEntity;

/**
 * AuthController의 Swagger 문서. 요청 처리와 검증(@Valid 등)은 AuthController에 둔다.
 */
public interface AuthControllerDocs {

    @Operation(summary = "이메일 회원가입")
    @SecurityRequirements
    ResponseEntity<MemberResponse> signup(SignupRequest request);

    @Operation(summary = "이메일 중복 확인", description = "가입 화면 안내용. 가입 API도 다시 검사한다")
    @SecurityRequirements
    ResponseEntity<AvailabilityResponse> checkEmail(EmailCheckRequest request);

    @Operation(summary = "닉네임 중복 확인", description = "가입 화면 안내용. 가입 API도 다시 검사한다")
    @SecurityRequirements
    ResponseEntity<AvailabilityResponse> checkNickname(NicknameCheckRequest request);

    @Operation(summary = "이메일 로그인", description = "Access Token은 응답 본문, Refresh Token은 HttpOnly 쿠키로 내려간다")
    @SecurityRequirements
    ResponseEntity<LoginResponse> login(LoginRequest request);

    @Operation(
            summary = "탈퇴 계정 복구",
            description = "탈퇴 후 2주 안이면 복구하고 바로 로그인한다. 로그인이 403 MEMBER_WITHDRAWN_EXCEPTION일 때 부른다")
    @SecurityRequirements
    ResponseEntity<LoginResponse> restore(LoginRequest request);

    @Operation(summary = "토큰 재발급", description = "Refresh Token 쿠키로 새 Access Token을 받는다. Refresh Token도 새로 바뀐다")
    @SecurityRequirements
    ResponseEntity<LoginResponse> reissue(String refreshToken);

    @Operation(summary = "로그아웃", description = "Refresh Token을 지우고 쿠키를 만료시킨다. 쿠키가 없어도 204")
    @SecurityRequirements
    ResponseEntity<Void> logout(String refreshToken);
}
