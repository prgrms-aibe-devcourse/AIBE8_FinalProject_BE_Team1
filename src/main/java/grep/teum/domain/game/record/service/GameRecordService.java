package grep.teum.domain.game.record.service;

import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.record.dto.GameRecordCount;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.entity.GameRecord;
import grep.teum.domain.game.record.mapper.GameRecordMapper;
import grep.teum.domain.game.record.repository.GameRecordRepository;
import grep.teum.domain.member.service.MemberService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 오목 대전 전적. 끝난 판을 남기고, 닉네임과 함께 승·패·무를 센다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GameRecordService {

    private final GameRecordRepository gameRecordRepository;
    private final GameRecordMapper gameRecordMapper;
    private final MemberService memberService;

    // 끝난 판을 한 줄 남긴다. OmokBattleService가 판이 끝날 때 한 번 부른다
    @Transactional
    public void save(OmokGame game) {
        gameRecordRepository.save(new GameRecord(game));
    }

    // 대국자 한 사람의 닉네임과 전적 (MATCHED에 담는다)
    public GamePlayerResponse getPlayer(Long memberId) {
        GameRecordCount count = gameRecordRepository.countByMemberId(memberId);
        String nickname = memberService.findNicknames(List.of(memberId)).get(memberId);
        return new GamePlayerResponse(nickname, count.wins(), count.losses(), count.draws());
    }

    // 내 전적과 최근 5판. 상대 닉네임은 한 번에 찾는다
    public MyGameRecordResponse getMyRecord(Long memberId) {
        List<GameRecord> recentRecords =
                gameRecordRepository.findTop5ByBlackMemberIdOrWhiteMemberIdOrderByIdDesc(memberId, memberId);
        Map<Long, String> nicknames = memberService.findNicknames(recentRecords.stream()
                .map(record -> record.opponentOf(memberId))
                .toList());
        List<RecentGame> recentGames = recentRecords.stream()
                .map(record -> gameRecordMapper.toRecentGame(record, memberId, nicknames))
                .toList();
        return new MyGameRecordResponse(getPlayer(memberId), recentGames);
    }
}
