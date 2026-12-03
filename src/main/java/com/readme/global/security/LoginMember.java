package com.readme.global.security;

/**
 * 로그인한 사용자. 컨트롤러에서 {@code @AuthenticationPrincipal LoginMember loginMember}로 받는다.
 */
public record LoginMember(Long memberId, String role) {}
