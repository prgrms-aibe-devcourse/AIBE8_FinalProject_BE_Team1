package com.readme.domain.member.dto;

import com.readme.domain.member.MemberRole;

public record MemberResponse(Long id, String email, String nickname, String friendCode, MemberRole role) {}
