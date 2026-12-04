package com.readme.domain.member.dto;

// 이메일 가입 회원만 비밀번호를 보낸다. 구글로만 가입한 회원은 본문 없이 요청한다
public record WithdrawRequest(String password) {}
