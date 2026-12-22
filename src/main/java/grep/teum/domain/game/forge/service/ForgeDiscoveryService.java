package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.entity.Discovery;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.repository.DiscoveryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 도감. 회원이 본 무기 모습(종류 × 모습 4가지)을 남긴다.
 *
 * <p>무기를 얻거나 새 모습에 오를 때 부른다. 부르는 쪽이 프로필 행을 잠근 상태라 같은 칸을 두 번 넣지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ForgeDiscoveryService {

    private final DiscoveryRepository discoveryRepository;

    // 무기의 지금 모습을 도감에 남긴다. 처음 보는 모습이면 true
    @Transactional
    public boolean discover(Weapon weapon) {
        if (discoveryRepository.existsByMemberIdAndKindAndTier(
                weapon.getMemberId(), weapon.getKind(), weapon.getTier())) {
            return false;
        }
        discoveryRepository.save(new Discovery(weapon.getMemberId(), weapon.getKind(), weapon.getTier()));
        return true;
    }
}
