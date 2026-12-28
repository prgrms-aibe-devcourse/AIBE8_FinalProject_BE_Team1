package grep.teum.domain.community.service;

import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.member.service.MemberService;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 작성자 id를 화면에 보일 이름으로 바꾼다.
 */
@Service
@RequiredArgsConstructor
public class AuthorService {

    private static final AuthorResponse WITHDRAWN_AUTHOR = new AuthorResponse(null, "탈퇴한 사용자");

    private final MemberService memberService;

    public Map<Long, AuthorResponse> getAuthors(Collection<Long> memberIds) {
        Map<Long, String> nicknames = memberService.findNicknames(memberIds);
        return memberIds.stream()
                .distinct()
                .collect(Collectors.toMap(Function.identity(), memberId -> toAuthor(memberId, nicknames)));
    }

    private AuthorResponse toAuthor(Long memberId, Map<Long, String> nicknames) {
        String nickname = nicknames.get(memberId);
        return nickname == null ? WITHDRAWN_AUTHOR : new AuthorResponse(memberId, nickname);
    }
}
