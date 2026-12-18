package com.readme.domain.member.controller;

import com.readme.domain.member.dto.request.NicknameChangeRequest;
import com.readme.domain.member.dto.request.PasswordChangeRequest;
import com.readme.domain.member.dto.request.WithdrawRequest;
import com.readme.domain.member.dto.response.MemberResponse;
import com.readme.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;

/**
 * MemberController의 Swagger 문서. 요청 처리와 검증(@Valid 등)은 MemberController에 둔다.
 */
public interface MemberControllerDocs {

    @Operation(summary = "닉네임 변경", description = "일주일에 한 번. 가입 후 첫 변경은 바로 가능")
    ResponseEntity<MemberResponse> changeNickname(LoginMember loginMember, NicknameChangeRequest request);

    @Operation(summary = "비밀번호 변경", description = "바꾸면 모든 기기에서 로그아웃된다")
    ResponseEntity<Void> changePassword(LoginMember loginMember, PasswordChangeRequest request);

    @Operation(summary = "회원 탈퇴", description = "이메일 가입 회원은 비밀번호를 보낸다. 모든 기기에서 로그아웃된다")
    ResponseEntity<Void> withdraw(LoginMember loginMember, WithdrawRequest request);

    @Operation(summary = "내 정보 조회")
    ResponseEntity<MemberResponse> getMyInfo(LoginMember loginMember);
}
