package com.readme.domain.member.dto.response;

import com.readme.domain.member.entity.MemberRole;
import com.readme.domain.member.entity.SignInMethod;

public record MemberResponse(
        Long id, String email, String nickname, String friendCode, MemberRole role, SignInMethod signInMethod) {}
