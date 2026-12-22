package grep.teum.domain.game.arcade.service;

import grep.teum.domain.game.arcade.entity.ArcadeRecord;
import grep.teum.domain.game.arcade.enums.ArcadeGame;
import grep.teum.domain.game.arcade.repository.ArcadeRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 처음 끝낸 게임의 빈 기록을 따로 커밋해서 만든다. 대장간 프로필(ForgeProfileCreator)과 같은 이유로, 같은 판이 동시에 끝났을 때
 * insert … on duplicate key update가 교착되지 않게 그냥 insert하고 곧바로 커밋한다.
 */
@Component
@RequiredArgsConstructor
public class ArcadeRecordCreator {

    private final ArcadeRecordRepository arcadeRecordRepository;

    // 이미 있으면 DataIntegrityViolationException. 이 트랜잭션만 되돌아가고 부른 쪽 트랜잭션은 그대로다
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void create(Long memberId, ArcadeGame game) {
        arcadeRecordRepository.saveAndFlush(new ArcadeRecord(memberId, game));
    }
}
