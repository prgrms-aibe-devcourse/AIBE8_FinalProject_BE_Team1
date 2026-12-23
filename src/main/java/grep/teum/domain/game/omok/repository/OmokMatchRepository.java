package grep.teum.domain.game.omok.repository;

import java.util.ArrayDeque;
import java.util.Queue;
import org.springframework.stereotype.Repository;

/**
 * 매칭을 기다리는 회원 줄(대기 목록). 메모리에 두고, 먼저 온 사람이 앞에 선다.
 *
 * <p>ArrayDeque는 동시에 만지면 안전하지 않다. OmokMatchService의 잠금 안에서만 쓴다.
 */
@Repository
public class OmokMatchRepository {

    private final Queue<Long> waiting = new ArrayDeque<>();

    public void addWaiting(Long memberId) {
        waiting.offer(memberId);
    }

    public boolean isWaiting(Long memberId) {
        return waiting.contains(memberId);
    }

    public int getWaitingSize() {
        return waiting.size();
    }

    // 맨 앞에서 기다리는 회원. 줄에서 빼지 않는다
    public Long peekWaitingMember() {
        return waiting.peek();
    }

    public Long getWaitingMember() {
        return waiting.poll();
    }

    public void removeWaiting(Long memberId) {
        waiting.remove(memberId);
    }
}
