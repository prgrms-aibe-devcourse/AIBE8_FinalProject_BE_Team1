package grep.teum.domain.game.omok.repository;

import grep.teum.domain.game.omok.dto.OmokInvite;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import org.springframework.stereotype.Repository;

/**
 * 답을 기다리는 친구 대국 초대. 메모리에 두고, 한 사람이 보낸 초대는 하나뿐이라 보낸 회원으로 찾는다.
 *
 * <p>HashMap은 동시에 만지면 안전하지 않다. OmokMatchService의 잠금 안에서만 쓴다.
 */
@Repository
public class OmokInviteRepository {

    // <보낸 회원 번호, 초대>
    private final Map<Long, OmokInvite> invites = new HashMap<>();

    public void save(OmokInvite invite) {
        invites.put(invite.inviterId(), invite);
    }

    public Optional<OmokInvite> findByInviterId(Long inviterId) {
        return Optional.ofNullable(invites.get(inviterId));
    }

    // 회원이 보냈거나 받은 초대
    public List<OmokInvite> findAllByMemberId(Long memberId) {
        return invites.values().stream().filter(invite -> invite.has(memberId)).toList();
    }

    // 조건에 맞는 초대를 빼고, 뺀 것을 돌려준다
    public List<OmokInvite> deleteAll(Predicate<OmokInvite> condition) {
        List<OmokInvite> deleted = invites.values().stream().filter(condition).toList();
        deleted.forEach(invite -> invites.remove(invite.inviterId()));
        return deleted;
    }
}
