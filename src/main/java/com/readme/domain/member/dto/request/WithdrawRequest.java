package com.readme.domain.member.dto.request;

import lombok.Getter;

// 이메일 가입 회원만 비밀번호를 보낸다. 구글로만 가입한 회원은 본문 없이 요청한다
@Getter
public class WithdrawRequest {

    private String password;
}
