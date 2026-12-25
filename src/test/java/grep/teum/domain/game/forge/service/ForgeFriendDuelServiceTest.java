package grep.teum.domain.game.forge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import grep.teum.domain.friend.service.FriendService;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResultResponse;
import grep.teum.domain.game.forge.dto.response.ForgeProfileResponse;
import grep.teum.domain.game.forge.entity.ForgeProfile;
import grep.teum.domain.game.forge.entity.Weapon;
import grep.teum.domain.game.forge.enums.DuelResult;
import grep.teum.domain.game.forge.enums.Rarity;
import grep.teum.domain.game.forge.enums.WeaponKind;
import grep.teum.domain.game.forge.repository.ForgeProfileRepository;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ForgeFriendDuelServiceTest {

    // 첫 무기는 녹슨 장검 (일반 +1, 전투력 100). 결투 운은 테스트가 정한다 (신청한 쪽, 방어한 쪽 순서)
    @MockitoBean
    private ForgeDice forgeDice;

    @Autowired
    private ForgeDuelService forgeDuelService;

    @Autowired
    private ForgeProfileService forgeProfileService;

    @Autowired
    private ForgeWeaponService forgeWeaponService;

    @Autowired
    private ForgeProfileRepository forgeProfileRepository;

    @Autowired
    private WeaponRepository weaponRepository;

    @Autowired
    private FriendService friendService;

    @Autowired
    private MemberRepository memberRepository;

    private Member me;
    private Member friend;

    @BeforeEach
    void setUp() {
        given(forgeDice.rollKind(any())).willReturn(WeaponKind.WANDERER);
        given(forgeDice.rollDuelLuck()).willReturn(1.05, 0.95);
        me = saveMember("forge-duel-me@test.com", "신청장인", "FORGEFRD01");
        friend = saveMember("forge-duel-friend@test.com", "방어장인", "FORGEFRD02");
        friendService.createFriend(me.getId(), friend.getFriendCode());
        forgeProfileService.getProfile(me.getId());
        forgeProfileService.getProfile(friend.getId());
    }

    private Member saveMember(String email, String nickname, String friendCode) {
        return memberRepository.save(Member.createByEmail(email, "pw", nickname, friendCode));
    }

    private void giveRepresentative(Member member, Rarity rarity, int level) {
        Weapon weapon = weaponRepository.save(new Weapon(member.getId(), WeaponKind.DAWN, rarity, level));
        forgeWeaponService.changeRepresentative(member.getId(), weapon.getId());
    }

    private void expectRejected(Long opponentId, ErrorCode errorCode) {
        assertThatThrownBy(() -> forgeDuelService.duelWithFriend(me.getId(), opponentId))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(errorCode));
        assertThat(forgeProfileService.getProfile(me.getId()).remainingDuels()).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY);
    }

    @Test
    void 신청한_쪽과_방어한_쪽이_모두_보상과_전적을_받는다() {
        ForgeDuelResultResponse result = forgeDuelService.duelWithFriend(me.getId(), friend.getId());

        assertThat(result.duel().result()).isEqualTo(DuelResult.WIN);
        assertThat(result.duel().opponentNickname()).isEqualTo("방어장인");
        assertThat(result.duel().dummy()).isFalse();
        assertThat(result.duel().defended()).isFalse();
        assertThat(result.rounds()).hasSize(ForgeRule.DUEL_ROUNDS);
        assertThat(result.gold()).isEqualTo(10_000);
        assertThat(result.remainingDuels()).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY - 1);
        ForgeProfileResponse friendProfile = forgeProfileService.getProfile(friend.getId());
        assertThat(friendProfile.gold()).isEqualTo(2_000);
        assertThat(friendProfile.duelLosses()).isEqualTo(1);
        assertThat(friendProfile.remainingDuels()).isEqualTo(ForgeRule.DUEL_LIMIT_PER_DAY);
    }

    @Test
    void 방어한_판은_방어한_사람_입장으로_뒤집어_기록에_나온다() {
        giveRepresentative(me, Rarity.EPIC, 15);
        forgeDuelService.duelWithFriend(me.getId(), friend.getId());

        ForgeDuelResponse mine = forgeDuelService.getMyDuels(me.getId()).getFirst();
        ForgeDuelResponse friends = forgeDuelService.getMyDuels(friend.getId()).getFirst();

        assertThat(friends.defended()).isTrue();
        assertThat(friends.result()).isEqualTo(DuelResult.LOSE);
        assertThat(friends.opponentNickname()).isEqualTo("신청장인");
        assertThat(friends.myWeapon()).isEqualTo(mine.opponentWeapon());
        assertThat(friends.opponentWeapon()).isEqualTo(mine.myWeapon());
        assertThat(friends.opponentPower()).isEqualTo(ForgeRule.power(Rarity.EPIC, 15));
        assertThat(friends.myScore()).isEqualByComparingTo(mine.opponentScore());
        assertThat(friends.opponentScore()).isEqualByComparingTo(mine.myScore());
        assertThat(friends.rewardGold()).isEqualTo(2_000);
    }

    @Test
    void 보상은_각자_자기_무기_단계와_상대와의_차이로_정한다() {
        giveRepresentative(friend, Rarity.EPIC, 15);
        given(forgeDice.rollDuelLuck()).willReturn(1.0);

        ForgeDuelResultResponse result = forgeDuelService.duelWithFriend(me.getId(), friend.getId());

        assertThat(result.duel().rewardGold()).isEqualTo(2_000);
        // 3단계 넘게 약한 상대를 이겨 +15 승 보상 3,000,000의 30%
        assertThat(forgeProfileService.getProfile(friend.getId()).gold()).isEqualTo(900_000);
    }

    @Test
    void 두_사람의_계정_보너스가_각자_점수에_붙는다() {
        ForgeProfile friendProfile =
                forgeProfileRepository.findByMemberIdForUpdate(friend.getId()).orElseThrow();
        for (int i = 0; i < 25; i++) {
            friendProfile.addMasteryBonus();
        }
        given(forgeDice.rollDuelLuck()).willReturn(1.0);

        ForgeDuelResponse duel =
                forgeDuelService.duelWithFriend(me.getId(), friend.getId()).duel();

        assertThat(duel.result()).isEqualTo(DuelResult.LOSE);
        assertThat(duel.myWeapon().power()).isEqualTo(100);
        assertThat(duel.opponentPower()).isEqualTo(110);
    }

    @Test
    void 신청_횟수는_더미_결투와_합쳐서_센다() {
        for (int i = 0; i < ForgeRule.DUEL_LIMIT_PER_DAY - 1; i++) {
            forgeDuelService.duelWithDummy(me.getId());
        }
        forgeDuelService.duelWithFriend(me.getId(), friend.getId());

        assertThatThrownBy(() -> forgeDuelService.duelWithFriend(me.getId(), friend.getId()))
                .isInstanceOfSatisfying(
                        BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORGE_DUEL_LIMIT_EXCEPTION));
    }

    @Test
    void 방어_보상은_하루_10번까지고_그_뒤에도_결투와_전적은_남는다() {
        given(forgeDice.rollDuelLuck()).willReturn(1.0);
        Member another = saveMember("forge-duel-another@test.com", "다른장인", "FORGEFRD03");
        friendService.createFriend(another.getId(), friend.getFriendCode());
        for (int i = 0; i < ForgeRule.DEFENSE_REWARD_LIMIT_PER_DAY; i++) {
            forgeDuelService.duelWithFriend(me.getId(), friend.getId());
        }

        forgeDuelService.duelWithFriend(another.getId(), friend.getId());

        ForgeProfileResponse friendProfile = forgeProfileService.getProfile(friend.getId());
        assertThat(friendProfile.gold()).isEqualTo(10 * 7_000);
        assertThat(friendProfile.duelDraws()).isEqualTo(11);
        assertThat(forgeDuelService.getMyDuels(friend.getId()).getFirst().rewardGold())
                .isZero();
    }

    @Test
    void 친구가_아니거나_나_자신이거나_탈퇴한_친구면_거절한다() {
        Member stranger = saveMember("forge-duel-stranger@test.com", "모르는장인", "FORGEFRD04");
        expectRejected(stranger.getId(), ErrorCode.NOT_FRIEND_EXCEPTION);
        expectRejected(me.getId(), ErrorCode.NOT_FRIEND_EXCEPTION);

        friend.withdraw(LocalDateTime.now());
        expectRejected(friend.getId(), ErrorCode.MEMBER_NOT_FOUND_EXCEPTION);
    }

    @Test
    void 대장간에_온_적_없는_친구면_거절하고_친구에게_무기를_만들지_않는다() {
        Member newcomer = saveMember("forge-duel-new@test.com", "새친구", "FORGEFRD05");
        friendService.createFriend(me.getId(), newcomer.getFriendCode());

        expectRejected(newcomer.getId(), ErrorCode.FORGE_OPPONENT_NO_WEAPON_EXCEPTION);
        assertThat(forgeProfileRepository.existsByMemberId(newcomer.getId())).isFalse();
    }

    @Test
    void 대표_무기를_잃은_친구면_거절한다() {
        ForgeProfile friendProfile =
                forgeProfileRepository.findByMemberIdForUpdate(friend.getId()).orElseThrow();
        friendProfile.changeRepresentative(null);

        expectRejected(friend.getId(), ErrorCode.FORGE_OPPONENT_NO_WEAPON_EXCEPTION);
    }
}
