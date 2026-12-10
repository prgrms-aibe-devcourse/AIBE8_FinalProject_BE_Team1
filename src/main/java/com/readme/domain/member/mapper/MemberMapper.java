package com.readme.domain.member.mapper;

import com.readme.domain.member.dto.response.MemberResponse;
import com.readme.domain.member.entity.Member;
import org.springframework.stereotype.Component;

@Component
public class MemberMapper {

    public MemberResponse toResponse(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getEmail(),
                member.getNickname(),
                member.getFriendCode(),
                member.getRole(),
                member.getSignInMethod());
    }
}
