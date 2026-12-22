package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.dto.ForgeRankRow;
import grep.teum.domain.game.forge.dto.response.ForgeRankingResponse;
import grep.teum.domain.game.forge.dto.response.ForgeRankingResponse.Ranker;
import grep.teum.domain.game.forge.mapper.ForgeRankingMapper;
import grep.teum.domain.game.forge.repository.WeaponRepository;
import grep.teum.domain.member.service.MemberService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 무기 랭킹. 한 사람당 대표 무기 하나로 줄을 세운다 (결투에 들고 나가는 무기와 같다).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ForgeRankingService {

    private static final int RANKING_PAGE_SIZE = 20;

    private final WeaponRepository weaponRepository;
    private final ForgeRankingMapper forgeRankingMapper;
    private final MemberService memberService;

    // 랭킹 한 쪽. 탈퇴한 회원은 뺀다. nickname을 주면 닉네임에 그 글자가 들어간 회원만, 전체 랭킹에서의 순위 그대로 보여 준다
    public ForgeRankingResponse getRanking(String nickname, int page) {
        Pageable pageable = PageRequest.of(page, RANKING_PAGE_SIZE);
        List<Long> withdrawnIds = memberService.findWithdrawnIds();
        Slice<ForgeRankRow> rows = StringUtils.hasText(nickname)
                ? findRankingByNickname(nickname, withdrawnIds, pageable)
                : weaponRepository.findRanking(withdrawnIds.isEmpty(), withdrawnIds, pageable);
        Map<Long, String> nicknames = memberService.findNicknames(
                rows.stream().map(ForgeRankRow::getMemberId).toList());
        List<Ranker> rankers = rows.stream()
                .map(row -> forgeRankingMapper.toRanker(row, nicknames))
                .toList();
        return new ForgeRankingResponse(rankers, rows.hasNext());
    }

    private Slice<ForgeRankRow> findRankingByNickname(String nickname, List<Long> withdrawnIds, Pageable pageable) {
        List<Long> memberIds = memberService.findIdsByNicknameContaining(nickname);
        if (memberIds.isEmpty()) {
            return new SliceImpl<>(List.of(), pageable, false);
        }
        return weaponRepository.findRankingOf(memberIds, withdrawnIds.isEmpty(), withdrawnIds, pageable);
    }
}
