package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.dto.response.ForgeCollectionResponse;
import grep.teum.domain.game.forge.dto.response.ForgeCollectionResponse.Entry;
import grep.teum.domain.game.forge.entity.Discovery;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.repository.DiscoveryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 도감. 회원이 본 무기 모습(종류 × 모습 5가지)을 남긴다.
 *
 * <p>무기를 얻거나 새 모습에 오를 때 부른다. 부르는 쪽이 프로필 행을 잠근 상태라 같은 칸을 두 번 넣지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ForgeDiscoveryService {

    private final DiscoveryRepository discoveryRepository;

    // 내 도감. 모은 칸과 전체 칸 수. 무기 종류가 늘면 전체 칸 수도 따라 는다
    public ForgeCollectionResponse getCollection(Long memberId) {
        List<Entry> discovered = discoveryRepository.findAllByMemberIdOrderByIdAsc(memberId).stream()
                .map(discovery -> new Entry(discovery.getKind(), discovery.getTier()))
                .toList();
        return new ForgeCollectionResponse(discovered, WeaponKind.values().length * ForgeRule.FORMS_PER_KIND);
    }

    // 도감이 한 칸이라도 찼는지
    public boolean hasDiscovered(Long memberId) {
        return discoveryRepository.existsByMemberId(memberId);
    }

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
