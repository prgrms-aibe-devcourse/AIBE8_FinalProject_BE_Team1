package grep.teum.domain.member.dto.response;

import grep.teum.domain.member.enums.MemberRole;
import grep.teum.domain.member.enums.SignInMethod;

public record MemberResponse(
        Long id, String email, String nickname, String friendCode, MemberRole role, SignInMethod signInMethod) {}
