package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 처음 온 회원의 빈 프로필을 따로 커밋해서 만든다.
 *
 * <p>insert … on duplicate key update로 만들면, 같은 회원의 요청이 동시에 여럿 올 때 기다리던 트랜잭션들이
 * 같은 행의 공유 잠금을 쥔 채 서로 쓰기 잠금을 기다리다 교착(deadlock)된다. 그냥 insert하고 곧바로 커밋하면,
 * 기다리던 쪽은 중복 키 오류만 받고 잠금을 더 요청하지 않는다.
 */
@Component
@RequiredArgsConstructor
public class ForgeProfileCreator {

    private final ForgeProfileRepository forgeProfileRepository;

    // 이미 있으면 DataIntegrityViolationException. 이 트랜잭션만 되돌아가고 부른 쪽 트랜잭션은 그대로다
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void create(Long memberId) {
        forgeProfileRepository.saveAndFlush(new ForgeProfile(memberId));
    }
}
