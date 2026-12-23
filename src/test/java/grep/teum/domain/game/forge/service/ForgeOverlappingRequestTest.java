package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockingDetails;

import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.EnhanceResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.enums.WeaponStatus;
import grep.teum.domain.game.forge.enums.WeaponType;
import grep.teum.domain.game.forge.repository.DiscoveryRepository;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

// 앞 요청이 커밋하기 직전에 같은 회원의 뒤 요청이 들어온 순간을 매번 똑같이 만든다.
// 요청마다 따로 커밋해야 해서 테스트에 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class ForgeOverlappingRequestTest {

    private static final int WAIT_SECONDS = 10;

    @MockitoBean
    private ForgeDice forgeDice;

    @MockitoSpyBean
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private ForgeWeaponService forgeWeaponService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private DiscoveryRepository discoveryRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Long memberId;
    private Long weaponId;

    @BeforeEach
    void setUp() {
        given(forgeDice.rollRarity()).willReturn(Rarity.COMMON);
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
        given(forgeDice.rollKind(any(WeaponType.class), any())).willReturn(WeaponKind.WANDERER);
        memberId = memberRepository
                .save(Member.createByEmail("forge-overlap@test.com", "pw", "겹친요청", "FORGEOVRLP"))
                .getId();
        weaponId = forgeProfileService.getProfile(memberId).representativeWeaponId();
        forgeProfileService.attend(memberId);
    }

    @AfterEach
    void tearDown() {
        discoveryRepository.deleteAll(discoveryRepository.findAll().stream()
                .filter(discovery -> discovery.getMemberId().equals(memberId))
                .toList());
        weaponRepository.deleteAll(weaponRepository.findAll().stream()
                .filter(weapon -> weapon.getMemberId().equals(memberId))
                .toList());
        forgeProfileRepository.deleteAll(forgeProfileRepository.findAll().stream()
                .filter(profile -> profile.getMemberId().equals(memberId))
                .toList());
        memberRepository.deleteById(memberId);
    }

    @Test
    void 잠그는_중에_온_팔기는_잠긴_무기로_보고_거절한다() {
        assertThatThrownBy(() -> overlap(
                        () -> forgeWeaponService.lock(memberId, weaponId),
                        () -> forgeWeaponService.sell(memberId, weaponId)))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(ErrorCode.FORGE_WEAPON_LOCKED_EXCEPTION));

        assertThat(weaponRepository.findById(weaponId)).get().matches(Weapon::isLocked);
    }

    @Test
    void 각성하는_중에_온_팔기는_없는_무기로_보고_골드를_주지_않는다() {
        Long maxLevelId = saveWeapon(ForgeRule.MAX_LEVEL);
        long goldBefore = gold();

        assertThatThrownBy(() -> overlap(
                        () -> forgeWeaponService.awaken(memberId, maxLevelId),
                        () -> forgeWeaponService.sell(memberId, maxLevelId)))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_FOUND_EXCEPTION));

        assertThat(gold()).isEqualTo(goldBefore);
    }

    @Test
    void 강화하다_부서지는_중에_온_팔기는_없는_무기로_보고_거절한다() {
        given(forgeDice.rollEnhance(any(), anyInt())).willReturn(EnhanceResult.DESTROY);

        assertThatThrownBy(() -> overlap(
                        () -> forgeWeaponService.enhance(memberId, weaponId),
                        () -> forgeWeaponService.sell(memberId, weaponId)))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        exception -> assertThat(exception.getErrorCode())
                                .isEqualTo(ErrorCode.FORGE_WEAPON_NOT_FOUND_EXCEPTION));

        assertThat(weaponRepository.findById(weaponId))
                .get()
                .extracting(Weapon::getStatus)
                .isEqualTo(WeaponStatus.DESTROYED);
    }

    @Test
    void 강화가_겹치면_앞_강화가_올린_단계에서_이어서_오른다() throws Exception {
        given(forgeDice.rollEnhance(any(), anyInt())).willReturn(EnhanceResult.SUCCESS);

        overlap(
                () -> forgeWeaponService.enhance(memberId, weaponId),
                () -> forgeWeaponService.enhance(memberId, weaponId));

        assertThat(weaponRepository.findById(weaponId))
                .get()
                .extracting(Weapon::getLevel)
                .isEqualTo(ForgeRule.MIN_LEVEL + 2);
    }

    @Test
    void 만들기가_겹쳐도_무기고_한도를_넘지_않는다() {
        for (int count = 1; count < ForgeRule.WEAPON_LIMIT - 1; count++) {
            saveWeapon(ForgeRule.MIN_LEVEL);
        }

        assertThatThrownBy(() ->
                        overlap(() -> forgeWeaponService.forge(memberId), () -> forgeWeaponService.forge(memberId)))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        exception ->
                                assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORGE_WEAPON_LIMIT_EXCEPTION));

        assertThat(weaponRepository.countByMemberIdAndStatus(memberId, WeaponStatus.ACTIVE))
                .isEqualTo(ForgeRule.WEAPON_LIMIT);
    }

    // 앞 요청이 프로필을 잠근 채 끝나기를 기다리는 동안 뒤 요청을 보내고, 뒤 요청이 잠금 앞까지 오면 앞 요청을 커밋한다
    private void overlap(Runnable first, Runnable second) throws Exception {
        CountDownLatch secondReachedLock = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<?> secondResult = transactionTemplate.execute(status -> {
                first.run();
                countDownBeforeLocking(secondReachedLock);
                Future<?> submitted = executor.submit(second);
                awaitLatch(secondReachedLock);
                return submitted;
            });
            secondResult.get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException exception) {
            throw (Exception) exception.getCause();
        }
    }

    // 저장소는 인터페이스라 callRealMethod를 쓸 수 없다. spy의 기본 동작이 진짜 저장소를 부른다
    private void countDownBeforeLocking(CountDownLatch latch) {
        Answer<?> realRepository =
                mockingDetails(forgeProfileRepository).getMockCreationSettings().getDefaultAnswer();
        doAnswer(invocation -> {
                    latch.countDown();
                    return realRepository.answer(invocation);
                })
                .when(forgeProfileRepository)
                .findByMemberIdForUpdate(anyLong());
    }

    private void awaitLatch(CountDownLatch latch) {
        try {
            assertThat(latch.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("뒤 요청을 기다리다 중단됐다", exception);
        }
    }

    private Long saveWeapon(int level) {
        return weaponRepository
                .save(new Weapon(memberId, WeaponKind.WANDERER, Rarity.COMMON, level))
                .getId();
    }

    private long gold() {
        return forgeProfileService.getProfile(memberId).gold();
    }
}
