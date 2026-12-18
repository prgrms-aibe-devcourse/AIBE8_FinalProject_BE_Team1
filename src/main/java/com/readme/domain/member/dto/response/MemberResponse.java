package com.readme.domain.member.dto.response;

import com.readme.domain.member.enums.MemberRole;
import com.readme.domain.member.enums.SignInMethod;

public record MemberResponse(
        Long id, String email, String nickname, String friendCode, MemberRole role, SignInMethod signInMethod) {}
