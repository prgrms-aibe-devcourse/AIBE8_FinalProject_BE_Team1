package grep.teum.domain.game.record.service;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.record.dto.OmokRankRow;
import grep.teum.domain.game.record.dto.response.FriendOmokRecordResponse;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse;
import grep.teum.domain.game.record.dto.response.MyGameRecordResponse.RecentGame;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse;
import grep.teum.domain.game.record.dto.response.OmokRankingResponse.Ranker;
import grep.teum.domain.game.record.entity.OmokRecord;
import grep.teum.domain.game.record.entity.OmokStat;
import grep.teum.domain.game.record.mapper.GameRecordMapper;
import grep.teum.domain.game.record.repository.OmokRecordRepository;
import grep.teum.domain.game.record.repository.OmokStatRepository;
import grep.teum.domain.member.service.MemberService;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 오목 대전 전적. 끝난 판을 남기면서 두 사람의 승·패·무를 올리고, 전적과 랭킹을 닉네임과 함께 보여 준다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GameRecordService {

    private static final int RANKING_PAGE_SIZE = 20;

    private final OmokRecordRepository omokRecordRepository;
    private final OmokStatRepository omokStatRepository;
    private final GameRecordMapper gameRecordMapper;
    private final MemberService memberService;

    // 끝난 판을 한 줄 남기고 두 사람의 전적에 더한다. 판을 끝낸 결과는 판마다 한 번만 나온다 (OmokBoardResult.isOver)
    // 같은 두 사람의 판이 동시에 끝나도 서로 기다리다 멈추지 않게 회원 id 순서로 잠근다
    @Transactional
    public void save(OmokBoardResult result) {
        OmokRecord record = omokRecordRepository.save(new OmokRecord(result));
        // 친구 대국은 상대 전적에만 남긴다. 점수에 넣으면 친구끼리 일부러 져 주며 랭킹을 올릴 수 있다
        if (record.isFriendGame()) {
            return;
        }
        Stream.of(record.getBlackMemberId(), record.getWhiteMemberId())
                .sorted()
                .forEach(memberId -> addToStat(record, memberId));
    }

    private void addToStat(OmokRecord record, Long memberId) {
        omokStatRepository.createIfAbsent(memberId, record.getCreatedAt());
        OmokStat stat = omokStatRepository.findByMemberIdForUpdate(memberId).orElseThrow();
        stat.add(record.resultOf(memberId), record.getCreatedAt());
    }

    // 대국자 한 사람의 닉네임과 전적·점수·티어·연승 (MATCHED·RESUMED·내 전적에 담는다). 둔 판이 없으면 처음 점수에 나머지는 0
    public GamePlayerResponse getPlayer(Long memberId) {
        String nickname = memberService.findNicknames(List.of(memberId)).get(memberId);
        return omokStatRepository
                .findByMemberId(memberId)
                .map(stat -> gameRecordMapper.toPlayer(nickname, stat))
                .orElseGet(() -> gameRecordMapper.toNewPlayer(nickname));
    }

    // 내 전적과 최근 5판. 상대 닉네임은 한 번에 찾는다
    public MyGameRecordResponse getMyRecord(Long memberId) {
        List<OmokRecord> recentRecords = omokRecordRepository.findRecent(memberId);
        Map<Long, String> nicknames = memberService.findNicknames(recentRecords.stream()
                .map(record -> record.opponentOf(memberId))
                .toList());
        List<RecentGame> recentGames = recentRecords.stream()
                .map(record -> gameRecordMapper.toRecentGame(record, memberId, nicknames))
                .toList();
        return new MyGameRecordResponse(getPlayer(memberId), recentGames);
    }

    // 친구 대국을 한 번이라도 둔 상대마다 한 줄. 지금은 친구가 아닌 회원도 들어 있다
    public List<FriendOmokRecordResponse> getFriendRecords(Long memberId) {
        return omokRecordRepository.findFriendRecords(memberId);
    }

    // 랭킹 한 쪽. 탈퇴한 회원은 뺀다. nickname을 주면 닉네임에 그 글자가 들어간 회원만, 전체 랭킹에서의 순위 그대로 보여 준다
    public OmokRankingResponse getRanking(String nickname, int page) {
        Pageable pageable = PageRequest.of(page, RANKING_PAGE_SIZE);
        List<Long> withdrawnIds = memberService.findWithdrawnIds();
        Slice<OmokRankRow> rows = StringUtils.hasText(nickname)
                ? findRankingByNickname(nickname, withdrawnIds, pageable)
                : omokStatRepository.findRanking(withdrawnIds.isEmpty(), withdrawnIds, pageable);
        Map<Long, String> nicknames = memberService.findNicknames(
                rows.stream().map(OmokRankRow::getMemberId).toList());
        List<Ranker> rankers = rows.stream()
                .map(row -> gameRecordMapper.toRanker(row, nicknames))
                .toList();
        return new OmokRankingResponse(rankers, rows.hasNext());
    }

    private Slice<OmokRankRow> findRankingByNickname(String nickname, List<Long> withdrawnIds, Pageable pageable) {
        List<Long> memberIds = memberService.findIdsByNicknameContaining(nickname);
        if (memberIds.isEmpty()) {
            return new SliceImpl<>(List.of(), pageable, false);
        }
        return omokStatRepository.findRankingOf(memberIds, withdrawnIds.isEmpty(), withdrawnIds, pageable);
    }
}
