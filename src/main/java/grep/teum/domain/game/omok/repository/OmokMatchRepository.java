package grep.teum.domain.game.omok.repository;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Optional;
import java.util.Queue;
import org.springframework.stereotype.Repository;

/**
 * 매칭을 기다리는 회원 줄(대기 목록). 메모리에 두고, 먼저 온 사람이 앞에 선다.
 *
 * <p>ArrayDeque는 동시에 만지면 안전하지 않다. OmokMatchService의 잠금 안에서만 쓴다.
 */
@Repository
public class OmokMatchRepository {

    private final Queue<Waiting> waiting = new ArrayDeque<>();

    public void addWaiting(Long memberId, Instant now) {
        waiting.offer(new Waiting(memberId, now));
    }

    public boolean isWaiting(Long memberId) {
        return waiting.stream().anyMatch(member -> member.memberId().equals(memberId));
    }

    public int getWaitingSize() {
        return waiting.size();
    }

    // 맨 앞에서 기다리는 회원. 줄에서 빼지 않는다
    public Long peekWaitingMember() {
        return waiting.element().memberId();
    }

    public Long getWaitingMember() {
        return waiting.remove().memberId();
    }

    public void removeWaiting(Long memberId) {
        waiting.removeIf(member -> member.memberId().equals(memberId));
    }

    // 맨 앞에서 기다리는 회원이 이 시각이나 그 전부터 기다렸으면 그 회원. 줄에서 빼지 않는다
    public Optional<Long> findWaitingSince(Instant time) {
        return Optional.ofNullable(waiting.peek())
                .filter(member -> !member.since().isAfter(time))
                .map(Waiting::memberId);
    }

    private record Waiting(Long memberId, Instant since) {}
}
