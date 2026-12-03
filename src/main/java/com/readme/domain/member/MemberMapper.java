package com.readme.domain.member;

import com.readme.domain.member.dto.MemberResponse;
import org.springframework.stereotype.Component;

@Component
public class MemberMapper {

    public MemberResponse toResponse(Member member) {
        return new MemberResponse(
                member.getId(), member.getEmail(), member.getNickname(), member.getFriendCode(), member.getRole());
    }
}
