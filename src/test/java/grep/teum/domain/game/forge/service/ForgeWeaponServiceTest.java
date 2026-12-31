package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import grep.teum.domain.game.forge.dto.response.ForgeEnhanceResponse;
import grep.teum.domain.game.forge.dto.response.ForgeSellResponse;
import grep.teum.domain.game.forge.dto.response.ForgeWeaponResponse;
import grep.teum.domain.game.forge.dto.response.ForgeWeaponResultResponse;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import grep.teum.domain.game.forge.enums.WeaponType;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForgeWeaponServiceTest {

    // 강화 결과·희귀도·종류를 테스트가 정한다. 첫 무기는 녹슨 장검(일반)
    @MockitoBean
    private ForgeDice forgeDice;

    @Autowired
    private ForgeWeaponService forgeWeaponService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;
    private Long starterId;

    @BeforeEach
    void setUp() {
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
        given(forgeDice.rollRarity()).willReturn(Rarity.COMMON);
        memberId = newMember("forge-weapon@test.com", "무기장인", "FORGEWPN01");
        starterId = forgeProfileService.getProfile(memberId).representativeWeaponId();
        forgeProfileService.attend(memberId); // 200,000G
    }

    private Long newMember(String email, String nickname, String friendCode) {
        return memberRepository
                .save(Member.createByEmail(email, "pw", nickname, friendCode))
                .getId();
    }

    private Weapon saveWeapon(Long ownerId, WeaponKind kind, Rarity rarity, int level) {
        return weaponRepository.save(new Weapon(ownerId, kind, rarity, level));
    }

    private long gold() {
        return forgeProfileService.getProfile(memberId).gold();
    }

    // 첫 무기를 level까지 강화한다. 비용이 모자라지 않게 골드를 넉넉히 준다
    private void raiseStarter(int level) {
        given(forgeDice.rollEnhance(any(), anyInt())).willReturn(EnhanceResult.SUCCESS);
        forgeProfileRepository.findByMemberIdForUpdate(memberId).orElseThrow().earnGold(10_000_000);
        for (int current = 1; current < level; current++) {
            forgeWeaponService.enhance(memberId, starterId);
        }
    }

    private void sellStarter() {
        forgeWeaponService.sell(memberId, starterId);
    }

    private ErrorCode errorOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException e) {
            return e.getErrorCode();
        }
        throw new AssertionError("BusinessException이 나야 한다");
    }

    @Test
    void 무기고는_만든_순이고_대표_무기와_다음_강화_비용_확률을_준다() {
        Weapon strong = saveWeapon(memberId, WeaponKind.DAWN, Rarity.EPIC, 10);

        var weapons = forgeWeaponService.getMyWeapons(memberId);

        assertThat(weapons).extracting(ForgeWeaponResponse::id).containsExactly(starterId, strong.getId());
        ForgeWeaponResponse epic = weapons.get(1);
        assertThat(epic.representative()).isFalse();
        assertThat(epic.nextCost()).isEqualTo(ForgeRule.enhanceCost(Rarity.EPIC, 10));
        assertThat(epic.nextChances()).isEqualTo(new ForgeWeaponResponse.Chances(297, 555, 90, 25, 33));
        assertThat(weapons.getFirst().representative()).isTrue();
        assertThat(weapons.getFirst().name()).isEqualTo("녹슨 장검");
    }

    @Test
    void 무기를_만들면_5000골드가_빠지고_처음_보는_무기면_도감에_남는다() {
        long goldBefore = gold();
        given(forgeDice.rollRarity()).willReturn(Rarity.RARE);
        given(forgeDice.rollKind(Rarity.RARE)).willReturn(WeaponKind.AZURE);

        ForgeWeaponResultResponse result = forgeWeaponService.forge(memberId);

        assertThat(result.weapon().kind()).isEqualTo(WeaponKind.AZURE);
        assertThat(result.weapon().rarity()).isEqualTo(Rarity.RARE);
        assertThat(result.weapon().level()).isEqualTo(1);
        assertThat(result.weapon().representative()).isFalse();
        assertThat(result.gold()).isEqualTo(goldBefore - ForgeRule.FORGE_COST);
        assertThat(result.newDiscovery()).isTrue();
        assertThat(forgeWeaponService.forge(memberId).newDiscovery()).isFalse();
    }

    @Test
    void 골드가_모자라면_만들지_못한다() {
        sellStarter();
        forgeProfileRepository.findByMemberIdForUpdate(memberId).orElseThrow().spendGold(gold());

        assertThat(errorOf(() -> forgeWeaponService.forge(memberId)))
                .isEqualTo(ErrorCode.FORGE_NOT_ENOUGH_GOLD_EXCEPTION);
    }

    @Test
    void 무기고가_가득_차면_만들지_못하고_하나를_팔면_다시_만든다() {
        for (int i = 1; i < ForgeRule.WEAPON_LIMIT; i++) {
            saveWeapon(memberId, WeaponKind.WANDERER, Rarity.COMMON, 1);
        }

        assertThat(errorOf(() -> forgeWeaponService.forge(memberId))).isEqualTo(ErrorCode.FORGE_WEAPON_LIMIT_EXCEPTION);
        assertThat(gold()).isEqualTo(200_000);

        sellStarter();
        assertThat(forgeWeaponService.forge(memberId).weapon().level()).isEqualTo(1);
    }

    @Test
    void 강화에_성공하면_한_단계_오르고_비용이_빠진다() {
        given(forgeDice.rollEnhance(Rarity.COMMON, 1)).willReturn(EnhanceResult.SUCCESS);

        ForgeEnhanceResponse result = forgeWeaponService.enhance(memberId, starterId);

        assertThat(result.result()).isEqualTo(EnhanceResult.SUCCESS);
        assertThat(result.weapon().level()).isEqualTo(2);
        assertThat(result.weapon().power()).isEqualTo(ForgeRule.power(Rarity.COMMON, 2));
        assertThat(result.gold()).isEqualTo(200_000 - ForgeRule.enhanceCost(Rarity.COMMON, 1));
        assertThat(result.tierChanged()).isFalse();
    }

    @Test
    void 도약하면_두_단계_오르고_비용은_한_번만_빠지며_새_모습도_도감에_남는다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.OAK, Rarity.COMMON, 5);
        given(forgeDice.rollEnhance(Rarity.COMMON, 5)).willReturn(EnhanceResult.JUMP);

        ForgeEnhanceResponse result = forgeWeaponService.enhance(memberId, weapon.getId());

        assertThat(result.result()).isEqualTo(EnhanceResult.JUMP);
        assertThat(result.weapon().level()).isEqualTo(7);
        assertThat(result.tierChanged()).isTrue();
        assertThat(result.newDiscovery()).isTrue();
        assertThat(result.gold()).isEqualTo(200_000 - ForgeRule.enhanceCost(Rarity.COMMON, 5));
    }

    @Test
    void 플러스6에_오르면_모습이_바뀌고_도감에_남는다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.OAK, Rarity.COMMON, 5);
        given(forgeDice.rollEnhance(Rarity.COMMON, 5)).willReturn(EnhanceResult.SUCCESS);

        ForgeEnhanceResponse result = forgeWeaponService.enhance(memberId, weapon.getId());

        assertThat(result.tierChanged()).isTrue();
        assertThat(result.newDiscovery()).isTrue();
        assertThat(result.weapon().name()).isEqualTo("떡갈나무 지팡이");
    }

    @Test
    void 유지는_단계가_그대로고_하락은_한_단계_내려간다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.DWARF, Rarity.COMMON, 10);
        given(forgeDice.rollEnhance(Rarity.COMMON, 10)).willReturn(EnhanceResult.KEEP, EnhanceResult.DOWN);

        assertThat(forgeWeaponService.enhance(memberId, weapon.getId()).weapon().level())
                .isEqualTo(10);
        ForgeEnhanceResponse down = forgeWeaponService.enhance(memberId, weapon.getId());

        assertThat(down.weapon().level()).isEqualTo(9);
        assertThat(down.weapon().bestLevel()).isEqualTo(10);
        assertThat(down.gold()).isEqualTo(200_000 - 2 * ForgeRule.enhanceCost(Rarity.COMMON, 10));
    }

    @Test
    void 대표_무기가_부서지면_추억의_서고로_가고_대표_무기가_없어진다() {
        given(forgeDice.rollEnhance(Rarity.COMMON, 1)).willReturn(EnhanceResult.DESTROY);

        ForgeEnhanceResponse result = forgeWeaponService.enhance(memberId, starterId);

        assertThat(result.weapon().status()).isEqualTo(WeaponStatus.DESTROYED);
        assertThat(forgeProfileService.getProfile(memberId).representativeWeaponId())
                .isNull();
        assertThat(forgeWeaponService.getMyWeapons(memberId)).isEmpty();
        assertThat(forgeWeaponService.getMemories(memberId))
                .extracting(ForgeWeaponResponse::id)
                .containsExactly(starterId);
    }

    @Test
    void 대표_무기가_없을_때_만든_무기가_대표_무기가_된다() {
        given(forgeDice.rollEnhance(Rarity.COMMON, 1)).willReturn(EnhanceResult.DESTROY);
        forgeWeaponService.enhance(memberId, starterId);

        ForgeWeaponResultResponse result = forgeWeaponService.forge(memberId);

        assertThat(result.weapon().representative()).isTrue();
        assertThat(forgeProfileService.getProfile(memberId).representativeWeaponId())
                .isEqualTo(result.weapon().id());
    }

    @Test
    void 플러스20은_더_강화할_수_없다() {
        Weapon max = saveWeapon(memberId, WeaponKind.GREATSWORD, Rarity.COMMON, ForgeRule.MAX_LEVEL);

        assertThat(errorOf(() -> forgeWeaponService.enhance(memberId, max.getId())))
                .isEqualTo(ErrorCode.FORGE_WEAPON_MAX_LEVEL_EXCEPTION);
    }

    @Test
    void 남의_무기나_부서진_무기는_없는_무기로_본다() {
        Long other = newMember("forge-other@test.com", "남의장인", "FORGEOTH01");
        Weapon othersWeapon = saveWeapon(other, WeaponKind.THIEF, Rarity.COMMON, 1);
        given(forgeDice.rollEnhance(Rarity.COMMON, 1)).willReturn(EnhanceResult.DESTROY);
        forgeWeaponService.enhance(memberId, starterId);

        assertThat(errorOf(() -> forgeWeaponService.enhance(memberId, othersWeapon.getId())))
                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_FOUND_EXCEPTION);
        assertThat(errorOf(() -> forgeWeaponService.enhance(memberId, starterId)))
                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_FOUND_EXCEPTION);
        assertThat(errorOf(() -> forgeWeaponService.changeRepresentative(memberId, othersWeapon.getId())))
                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 플러스20_일반_무기를_각성하면_같은_종류의_에픽_플러스10이_되고_대표_무기도_옮겨_간다() {
        Weapon max = saveWeapon(memberId, WeaponKind.WOODCUTTER, Rarity.COMMON, ForgeRule.MAX_LEVEL);
        forgeWeaponService.changeRepresentative(memberId, max.getId());
        given(forgeDice.rollKind(WeaponType.AXE, Rarity.EPIC)).willReturn(WeaponKind.MAGMA);

        ForgeWeaponResultResponse result = forgeWeaponService.awaken(memberId, max.getId());

        assertThat(result.weapon().kind()).isEqualTo(WeaponKind.MAGMA);
        assertThat(result.weapon().rarity()).isEqualTo(Rarity.EPIC);
        assertThat(result.weapon().level()).isEqualTo(Rarity.COMMON.getAwakenLevel());
        assertThat(result.weapon().representative()).isTrue();
        assertThat(result.newDiscovery()).isTrue();
        assertThat(weaponRepository.findById(max.getId()).orElseThrow().getStatus())
                .isEqualTo(WeaponStatus.AWAKENED);
    }

    @Test
    void 플러스20_에픽을_각성하면_같은_종류의_레전더리_플러스14가_되고_전투력이_조금_오른다() {
        Weapon epic = saveWeapon(memberId, WeaponKind.STARGAZER, Rarity.EPIC, ForgeRule.MAX_LEVEL);
        given(forgeDice.rollKind(WeaponType.STAFF, Rarity.LEGENDARY)).willReturn(WeaponKind.VIOLET);

        ForgeWeaponResultResponse result = forgeWeaponService.awaken(memberId, epic.getId());

        assertThat(result.weapon().kind()).isEqualTo(WeaponKind.VIOLET);
        assertThat(result.weapon().rarity()).isEqualTo(Rarity.LEGENDARY);
        assertThat(result.weapon().level()).isEqualTo(14);
        assertThat(result.weapon().power()).isGreaterThan(epic.getPower());
    }

    @Test
    void 플러스20이_아니거나_레전더리_특별이면_각성할_수_없다() {
        Weapon legendary = saveWeapon(memberId, WeaponKind.HERO, Rarity.LEGENDARY, ForgeRule.MAX_LEVEL);
        Weapon special = saveWeapon(memberId, WeaponKind.LEEK, Rarity.SPECIAL, ForgeRule.MAX_LEVEL);

        assertThat(errorOf(() -> forgeWeaponService.awaken(memberId, starterId)))
                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_AWAKENABLE_EXCEPTION);
        assertThat(errorOf(() -> forgeWeaponService.awaken(memberId, legendary.getId())))
                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_AWAKENABLE_EXCEPTION);
        assertThat(errorOf(() -> forgeWeaponService.awaken(memberId, special.getId())))
                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_AWAKENABLE_EXCEPTION);
    }

    @Test
    void 마지막_무기를_팔면_무기가_없고_첫_무기를_다시_주지_않는다() {
        sellStarter();

        assertThat(forgeWeaponService.getMyWeapons(memberId)).isEmpty();
        assertThat(forgeProfileService.getProfile(memberId).representativeWeaponId())
                .isNull();
    }

    @Test
    void 대표_무기를_팔면_남은_무기_중_가장_센_것이_대표_무기가_된다() {
        saveWeapon(memberId, WeaponKind.OAK, Rarity.COMMON, 3);
        Weapon strongest = saveWeapon(memberId, WeaponKind.DAWN, Rarity.EPIC, 3);

        sellStarter();

        assertThat(forgeProfileService.getProfile(memberId).representativeWeaponId())
                .isEqualTo(strongest.getId());
    }

    @Test
    void 일반_무기를_처음_플러스20으로_만들면_계정_전투력이_오르고_같은_종류를_또_만들면_안_오른다() {
        raiseStarter(ForgeRule.MAX_LEVEL);
        assertThat(forgeProfileService.getProfile(memberId).powerBonus()).isEqualTo(ForgeRule.POWER_BONUS_PER_MASTERY);

        Weapon sameKind = saveWeapon(memberId, WeaponKind.WANDERER, Rarity.COMMON, 19);
        forgeWeaponService.enhance(memberId, sameKind.getId());

        assertThat(forgeProfileService.getProfile(memberId).powerBonus()).isEqualTo(ForgeRule.POWER_BONUS_PER_MASTERY);
    }

    @Test
    void 플러스19까지나_희귀_이상의_플러스20은_계정_전투력을_올리지_않는다() {
        raiseStarter(ForgeRule.MAX_LEVEL - 1);
        Weapon rare = saveWeapon(memberId, WeaponKind.AZURE, Rarity.RARE, 19);
        forgeWeaponService.enhance(memberId, rare.getId());

        assertThat(forgeProfileService.getProfile(memberId).powerBonus()).isZero();
    }

    @Test
    void 무기를_팔면_골드를_받고_무기고에서_사라진다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.FROST, Rarity.RARE, 5);

        ForgeSellResponse result = forgeWeaponService.sell(memberId, weapon.getId());

        assertThat(result.price()).isEqualTo(ForgeRule.sellPrice(Rarity.RARE, 5));
        assertThat(result.gold()).isEqualTo(200_000 + result.price());
        assertThat(weaponRepository.findById(weapon.getId())).isEmpty();
    }

    @Test
    void 가운데_무기를_팔아도_남은_무기의_순서가_그대로다() {
        Weapon weak = saveWeapon(memberId, WeaponKind.OAK, Rarity.COMMON, 1);
        Weapon strong = saveWeapon(memberId, WeaponKind.HERO, Rarity.LEGENDARY, 12);

        forgeWeaponService.sell(memberId, weak.getId());

        assertThat(forgeWeaponService.getMyWeapons(memberId))
                .extracting(ForgeWeaponResponse::id)
                .containsExactly(starterId, strong.getId());
    }

    @Test
    void 잠근_무기는_팔_수_없고_풀면_팔_수_있다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.FROST, Rarity.RARE, 5);
        forgeWeaponService.lock(memberId, weapon.getId());

        assertThat(errorOf(() -> forgeWeaponService.sell(memberId, weapon.getId())))
                .isEqualTo(ErrorCode.FORGE_WEAPON_LOCKED_EXCEPTION);
        assertThat(weaponRepository.findById(weapon.getId())).isPresent();
        assertThat(forgeProfileService.getProfile(memberId).gold()).isEqualTo(200_000);

        forgeWeaponService.unlock(memberId, weapon.getId());
        forgeWeaponService.sell(memberId, weapon.getId());
        assertThat(weaponRepository.findById(weapon.getId())).isEmpty();
    }

    @Test
    void 강화로_플러스20이_되면_자동으로_잠겨_팔_수_없다() {
        raiseStarter(ForgeRule.MAX_LEVEL - 1);
        assertThat(weaponRepository.findById(starterId).orElseThrow().isLocked())
                .isFalse();

        assertThat(forgeWeaponService.enhance(memberId, starterId).weapon().locked())
                .isTrue();
        assertThat(errorOf(() -> forgeWeaponService.sell(memberId, starterId)))
                .isEqualTo(ErrorCode.FORGE_WEAPON_LOCKED_EXCEPTION);
    }

    @Test
    void 잠근_무기를_각성하면_새_무기도_잠겨_있다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.FROST, Rarity.RARE, 20);
        given(forgeDice.rollKind(any(), any())).willReturn(WeaponKind.STARGAZER);
        forgeWeaponService.lock(memberId, weapon.getId());

        assertThat(forgeWeaponService.awaken(memberId, weapon.getId()).weapon().locked())
                .isTrue();
    }

    @Test
    void 남의_무기는_잠글_수_없다() {
        Long other = newMember("forge-lock@test.com", "잠금장인", "FORGELCK01");
        Weapon others = saveWeapon(other, WeaponKind.FROST, Rarity.RARE, 5);

        assertThat(errorOf(() -> forgeWeaponService.lock(memberId, others.getId())))
                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 대표_무기를_바꾼다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.OAK, Rarity.COMMON, 3);

        forgeWeaponService.changeRepresentative(memberId, weapon.getId());

        assertThat(forgeProfileService.getProfile(memberId).representativeWeaponId())
                .isEqualTo(weapon.getId());
    }

    @Test
    void 처음_온_회원이_무기고부터_열어도_첫_무기가_보인다() {
        Long newcomer = newMember("forge-new@test.com", "새장인", "FORGENEW01");

        assertThat(forgeWeaponService.getMyWeapons(newcomer)).singleElement().satisfies(weapon -> {
            assertThat(weapon.representative()).isTrue();
            assertThat(weapon.level()).isEqualTo(1);
        });
    }

    @Test
    void 확률표_인자는_무기의_희귀도와_단계다() {
        Weapon weapon = saveWeapon(memberId, WeaponKind.BLOOM, Rarity.RARE, 7);
        given(forgeDice.rollEnhance(any(), anyInt())).willReturn(EnhanceResult.KEEP);

        forgeWeaponService.enhance(memberId, weapon.getId());

        verify(forgeDice).rollEnhance(Rarity.RARE, 7);
    }
}
