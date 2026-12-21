package grep.teum.domain.game.omok.repository;

import grep.teum.domain.game.omok.service.OmokGame;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/**
 * 진행 중인 판을 메모리에 둔다. 서버를 끄면 사라진다.
 *
 * <p>오목 한 판은 길어야 몇십 분이고 한 수마다 판이 바뀌어서 DB에 두지 않는다. 전적은 끝난 판의 결과만 DB에 저장한다.
 * 여러 요청이 동시에 들어와도 안전하게 ConcurrentHashMap을 쓴다.
 */
@Repository
public class OmokGameRepository {

    // <판 번호, 판>
    private final Map<String, OmokGame> games = new ConcurrentHashMap<>();
    // <회원번호, 판 번호>
    private final Map<Long, String> gameIdByMember = new ConcurrentHashMap<>();

    // 게임 판 저장 메서드
    public OmokGame save(OmokGame game) {
        games.put(game.getId(), game);
        return game;
    }

    // 판 번호로 게임 찾기 메서드
    public Optional<OmokGame> findById(String id) {
        return Optional.ofNullable(games.get(id));
    }

    // 지금 메모리에 있는 판 전부. 목록을 복사해 주므로 도는 동안 판이 늘거나 줄어도 괜찮다
    public List<OmokGame> findAll() {
        return List.copyOf(games.values());
    }

    // 회원 번호에 해당하는 판 번호 저장
    public void saveGameIdByMember(Long memberId, String gameId) {
        gameIdByMember.put(memberId, gameId);
    }

    // 회원 번호로 판 번호를 찾는 메서드
    public Optional<String> findGameIdByMemberId(Long memberId) {
        return Optional.ofNullable(gameIdByMember.get(memberId));
    }

    // 게임 끝나면 판에서 이름 지우기
    public void deleteMember(Long memberId) {
        gameIdByMember.remove(memberId);
    }
}
