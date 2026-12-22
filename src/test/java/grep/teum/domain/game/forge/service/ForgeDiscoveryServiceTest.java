package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import grep.teum.domain.game.forge.dto.response.ForgeCollectionResponse;
import grep.teum.domain.game.forge.dto.response.ForgeCollectionResponse.Entry;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForgeDiscoveryServiceTest {

    @MockitoBean
    private ForgeDice forgeDice;

    @Autowired
    private ForgeDiscoveryService forgeDiscoveryService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private ForgeWeaponService forgeWeaponService;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void 도감에는_모은_칸이_먼저_모은_순으로_있고_전체는_무기_종류_수의_4배다() {
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
        given(forgeDice.rollEnhance(Rarity.COMMON, 5)).willReturn(EnhanceResult.SUCCESS);
        Long memberId = memberRepository
                .save(Member.createByEmail("forge-collection@test.com", "pw", "도감장인", "FCOLLECT01"))
                .getId();
        forgeProfileService.attend(memberId); // 첫 무기 → 녹슨 장검 (모습 0)
        Weapon oak = weaponRepository.save(new Weapon(memberId, WeaponKind.OAK, Rarity.COMMON, 5));
        forgeWeaponService.enhance(memberId, oak.getId()); // +6 → 떡갈나무 지팡이 (모습 1)

        ForgeCollectionResponse collection = forgeDiscoveryService.getCollection(memberId);

        assertThat(collection.discovered())
                .containsExactly(new Entry(WeaponKind.WANDERER, 0), new Entry(WeaponKind.OAK, 1));
        assertThat(collection.total()).isEqualTo(WeaponKind.values().length * ForgeRule.FORMS_PER_KIND);
    }

    @Test
    void 대장간에_처음_오기_전이면_도감이_비어_있다() {
        assertThat(forgeDiscoveryService.getCollection(-1L).discovered()).isEmpty();
    }
}
