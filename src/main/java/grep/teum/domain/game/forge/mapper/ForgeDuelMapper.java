package grep.teum.domain.game.forge.mapper;

import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse.DuelWeapon;
import grep.teum.domain.game.forge.entity.Duel;
import org.springframework.stereotype.Component;

@Component
public class ForgeDuelMapper {

    // memberId 입장의 결투 한 판. 기록은 신청한 사람 기준이라, 방어한 사람이면 양쪽을 바꾸고 결과를 뒤집는다
    public ForgeDuelResponse toResponse(Duel duel, Long memberId, String opponentNickname) {
        return duel.isDefendedBy(memberId)
                ? toDefenderResponse(duel, opponentNickname)
                : toChallengerResponse(duel, opponentNickname);
    }

    private ForgeDuelResponse toChallengerResponse(Duel duel, String opponentNickname) {
        return new ForgeDuelResponse(
                duel.getId(),
                duel.getResult(),
                duel.getChallengerScore(),
                duel.getDefenderScore(),
                toChallengerWeapon(duel),
                duel.isAgainstDummy(),
                false,
                opponentNickname,
                duel.isAgainstDummy() ? null : toDefenderWeapon(duel),
                duel.getDefenderPower(),
                duel.getChallengerRewardGold(),
                duel.getCreatedAt());
    }

    private ForgeDuelResponse toDefenderResponse(Duel duel, String opponentNickname) {
        return new ForgeDuelResponse(
                duel.getId(),
                duel.getResult().opposite(),
                duel.getDefenderScore(),
                duel.getChallengerScore(),
                toDefenderWeapon(duel),
                false,
                true,
                opponentNickname,
                toChallengerWeapon(duel),
                duel.getChallengerPower(),
                duel.getDefenderRewardGold(),
                duel.getCreatedAt());
    }

    private DuelWeapon toChallengerWeapon(Duel duel) {
        return new DuelWeapon(
                duel.getChallengerKind(),
                duel.getChallengerRarity(),
                duel.getChallengerKind().nameAt(duel.getChallengerLevel()),
                duel.getChallengerLevel(),
                duel.getChallengerPower());
    }

    private DuelWeapon toDefenderWeapon(Duel duel) {
        return new DuelWeapon(
                duel.getDefenderKind(),
                duel.getDefenderRarity(),
                duel.getDefenderKind().nameAt(duel.getDefenderLevel()),
                duel.getDefenderLevel(),
                duel.getDefenderPower());
    }
}
