package grep.teum.domain.community.service;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.community.dto.response.AuthorResponse;
import grep.teum.domain.member.service.MemberService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 글·댓글 작성자를 화면에 보일 이름으로 바꾸고, 보이면 안 되는 작성자를 알려 준다.
 */
@Service
@RequiredArgsConstructor
public class AuthorService {

    private static final AuthorResponse WITHDRAWN_AUTHOR = new AuthorResponse(null, "탈퇴한 사용자");

    private final MemberService memberService;
    private final MemberBlockService memberBlockService;

    // 차단한 사이인 회원들. 로그인하지 않았으면 viewerId가 null이고 모두 보인다
    public List<Long> getHiddenMemberIds(Long viewerId) {
        return viewerId == null ? List.of() : memberBlockService.getBlockRelatedMemberIds(viewerId);
    }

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
