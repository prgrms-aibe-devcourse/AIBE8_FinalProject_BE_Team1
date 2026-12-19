package grep.teum.domain.member.mapper;

import grep.teum.domain.member.dto.response.MemberResponse;
import grep.teum.domain.member.entity.Member;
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
