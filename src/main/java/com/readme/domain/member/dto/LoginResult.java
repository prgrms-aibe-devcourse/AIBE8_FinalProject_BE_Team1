package com.readme.domain.member.dto;

// 서비스가 컨트롤러에 넘기는 값. Refresh Token은 응답 본문이 아니라 쿠키로 내려간다
public record LoginResult(String accessToken, String refreshToken) {}
