package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;

import grep.teum.domain.game.forge.dto.response.ForgeRankingResponse;
import grep.teum.domain.game.forge.dto.response.ForgeRankingResponse.Ranker;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForgeRankingServiceTest {

    // 첫 무기는 늘 녹슨 장검(일반 +1, 전투력 100)
    @MockitoBean
    private ForgeDice forgeDice;

    @Autowired
    private ForgeRankingService forgeRankingService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private ForgeWeaponService forgeWeaponService;

    @Autowired
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private MemberRepository memberRepository;

    @BeforeEach
    void setUp() {
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
    }

    // 대장간에 온 회원. representative가 있으면 그 무기를 만들어 대표 무기로 정한다
    private Long smith(String nickname, String friendCode, Weapon representative) {
        Long memberId = memberRepository
                .save(Member.createByEmail(friendCode + "@test.com", "pw", nickname, friendCode))
                .getId();
        forgeProfileService.getProfile(memberId);
        if (representative != null) {
            Weapon saved = weaponRepository.save(new Weapon(
                    memberId, representative.getKind(), representative.getRarity(), representative.getLevel()));
            forgeWeaponService.changeRepresentative(memberId, saved.getId());
        }
        return memberId;
    }

    private static Weapon weapon(WeaponKind kind, Rarity rarity, int level) {
        return new Weapon(0L, kind, rarity, level);
    }

    private List<Ranker> rankersOf(String nickname) {
        return forgeRankingService.getRanking(nickname, 0).rankers();
    }

    @Test
    void 대표_무기의_전투력_순이고_같으면_그_단계에_먼저_오른_사람이_위다() {
        smith("무기순위C", "FRANK00003", weapon(WeaponKind.GREATSWORD, Rarity.COMMON, 10));
        smith("무기순위A", "FRANK00001", weapon(WeaponKind.DAWN, Rarity.EPIC, 10));
        smith("무기순위D", "FRANK00004", weapon(WeaponKind.WANDERER, Rarity.COMMON, 10)); // C와 같은 전투력, 나중에 오름
        smith("무기순위B", "FRANK00002", weapon(WeaponKind.AZURE, Rarity.RARE, 12));

        List<Ranker> rankers = rankersOf("무기순위");

        assertThat(rankers).extracting(Ranker::nickname).containsExactly("무기순위A", "무기순위B", "무기순위C", "무기순위D");
        assertThat(rankers).extracting(Ranker::rank).isSorted().doesNotHaveDuplicates();
        Ranker first = rankers.getFirst();
        assertThat(first.kind()).isEqualTo(WeaponKind.DAWN);
        assertThat(first.rarity()).isEqualTo(Rarity.EPIC);
        assertThat(first.name()).isEqualTo("금빛 태양검");
        assertThat(first.power()).isEqualTo(ForgeRule.power(Rarity.EPIC, 10));
    }

    @Test
    void 같은_무기면_계정_보너스가_있는_사람이_위고_전투력도_보너스를_더해_보여_준다() {
        smith("보너스순위A", "FRANK00031", weapon(WeaponKind.WANDERER, Rarity.COMMON, 10));
        Long mastered = smith("보너스순위B", "FRANK00032", weapon(WeaponKind.WANDERER, Rarity.COMMON, 10));
        ForgeProfile profile =
                forgeProfileRepository.findByMemberIdForUpdate(mastered).orElseThrow();
        for (int i = 0; i < 5; i++) {
            profile.addMasteryBonus();
        }
        forgeProfileRepository.flush();

        List<Ranker> rankers = rankersOf("보너스순위");

        int power = ForgeRule.power(Rarity.COMMON, 10);
        assertThat(rankers).extracting(Ranker::nickname).containsExactly("보너스순위B", "보너스순위A");
        assertThat(rankers)
                .extracting(Ranker::power)
                .containsExactly(ForgeRule.boostedPower(power, profile.getPowerBonus()), power);
    }

    @Test
    void 대표가_아닌_더_센_무기가_있어도_한_사람당_대표_무기_한_줄이다() {
        Long memberId = smith("한줄장인", "FRANK00010", null);
        weaponRepository.save(new Weapon(memberId, WeaponKind.MAGMA, Rarity.EPIC, 20));

        assertThat(rankersOf("한줄장인")).singleElement().satisfies(ranker -> {
            assertThat(ranker.kind()).isEqualTo(WeaponKind.WANDERER);
            assertThat(ranker.level()).isEqualTo(1);
        });
    }

    @Test
    void 대표_무기가_부서진_회원은_빠진다() {
        Long memberId = smith("부서진장인", "FRANK00020", null);
        given(forgeDice.rollEnhance(any(), anyInt())).willReturn(EnhanceResult.DESTROY);
        forgeProfileService.attend(memberId);
        Long starterId = forgeProfileService.getProfile(memberId).representativeWeaponId();

        forgeWeaponService.enhance(memberId, starterId);

        assertThat(rankersOf("부서진장인")).isEmpty();
    }

    @Test
    void 탈퇴한_회원은_빠지고_뒤_사람의_순위가_당겨진다() {
        smith("탈퇴무기1", "FRANK00031", weapon(WeaponKind.DAWN, Rarity.EPIC, 15));
        Long withdrawn = smith("탈퇴무기2", "FRANK00032", weapon(WeaponKind.MAGMA, Rarity.EPIC, 12));
        smith("탈퇴무기3", "FRANK00033", weapon(WeaponKind.STARGAZER, Rarity.EPIC, 11));
        List<Ranker> before = rankersOf("탈퇴무기");

        memberRepository.findById(withdrawn).orElseThrow().withdraw(LocalDateTime.now());

        List<Ranker> after = rankersOf("탈퇴무기");
        assertThat(after).extracting(Ranker::nickname).containsExactly("탈퇴무기1", "탈퇴무기3");
        assertThat(after.get(0).rank()).isEqualTo(before.get(0).rank());
        assertThat(after.get(1).rank()).isEqualTo(before.get(2).rank() - 1);
    }

    @Test
    void 닉네임으로_찾으면_전체_랭킹의_순위를_그대로_준다() {
        smith("검색무기왕", "FRANK00041", weapon(WeaponKind.DAWN, Rarity.EPIC, 18));
        smith("검색무기졸", "FRANK00042", weapon(WeaponKind.WANDERER, Rarity.COMMON, 3));

        List<Ranker> all = rankersOf("검색무기");
        List<Ranker> found = rankersOf("무기졸");

        assertThat(found).singleElement().isEqualTo(all.get(1));
    }

    @Test
    void 검색어에_맞는_회원이_없으면_빈_목록이다() {
        ForgeRankingResponse ranking = forgeRankingService.getRanking("없는대장장이", 0);

        assertThat(ranking.rankers()).isEmpty();
        assertThat(ranking.hasNext()).isFalse();
    }

    @Test
    void 한_쪽에_20명씩_나누고_다음_쪽이_있는지_알려_준다() {
        for (int i = 0; i < 21; i++) {
            smith("무기쪽" + i, "FPAGE%05d".formatted(i), null);
        }

        ForgeRankingResponse firstPage = forgeRankingService.getRanking("무기쪽", 0);
        ForgeRankingResponse secondPage = forgeRankingService.getRanking("무기쪽", 1);

        assertThat(firstPage.rankers()).hasSize(20);
        assertThat(firstPage.hasNext()).isTrue();
        assertThat(secondPage.rankers()).hasSize(1);
        assertThat(secondPage.hasNext()).isFalse();
    }
}
