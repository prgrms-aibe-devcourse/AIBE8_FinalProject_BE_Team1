package grep.teum.domain.game.forge.mapper;

import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse;
import grep.teum.domain.game.forge.dto.response.ForgeDuelResponse.DuelWeapon;
import grep.teum.domain.game.forge.entity.Duel;
import org.springframework.stereotype.Component;

@Component
public class ForgeDuelMapper {

    // 신청한 사람 입장의 결투 한 판. 친구 결투가 생기면 방어한 사람 입장도 여기서 뒤집는다
    public ForgeDuelResponse toChallengerResponse(Duel duel) {
        DuelWeapon myWeapon = new DuelWeapon(
                duel.getChallengerKind(),
                duel.getChallengerRarity(),
                duel.getChallengerKind().nameAt(duel.getChallengerLevel()),
                duel.getChallengerLevel(),
                duel.getChallengerPower());
        DuelWeapon opponentWeapon = duel.isAgainstDummy()
                ? null
                : new DuelWeapon(
                        duel.getDefenderKind(),
                        duel.getDefenderRarity(),
                        duel.getDefenderKind().nameAt(duel.getDefenderLevel()),
                        duel.getDefenderLevel(),
                        duel.getDefenderPower());
        return new ForgeDuelResponse(
                duel.getId(),
                duel.getResult(),
                duel.getChallengerScore(),
                duel.getDefenderScore(),
                myWeapon,
                duel.isAgainstDummy(),
                null,
                opponentWeapon,
                duel.getDefenderPower(),
                duel.getChallengerRewardGold(),
                duel.getCreatedAt());
    }
}
