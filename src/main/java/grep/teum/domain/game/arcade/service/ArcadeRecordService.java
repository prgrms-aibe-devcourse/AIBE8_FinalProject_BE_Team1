package grep.teum.domain.game.arcade.service;

import grep.teum.domain.game.arcade.dto.request.ArcadeRecordRequest;
import grep.teum.domain.game.arcade.dto.response.ArcadeRecordResponse;
import grep.teum.domain.game.arcade.dto.response.ArcadeRecordSaveResponse;
import grep.teum.domain.game.arcade.entity.ArcadeRecord;
import grep.teum.domain.game.arcade.enums.ArcadeGame;
import grep.teum.domain.game.arcade.mapper.ArcadeRecordMapper;
import grep.teum.domain.game.arcade.repository.ArcadeRecordRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 혼자 하는 미니게임의 내 기록. 랭킹 없이 게임마다 끝낸 판 수와 최고 기록만 남긴다.
 *
 * <p>점수와 걸린 시간은 브라우저가 보낸 값을 믿는다. 남과 겨루지 않는 내 기록이라 판을 서버에서 다시 확인하지 않고, 그 게임에서 낼 수 없는 점수만 막는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArcadeRecordService {

    private final ArcadeRecordRepository arcadeRecordRepository;
    private final ArcadeRecordCreator arcadeRecordCreator;
    private final ArcadeRecordMapper arcadeRecordMapper;

    // 모든 게임의 내 기록. 순서는 ArcadeGame 순서이고, 끝낸 판이 없는 게임도 빈 기록으로 넣는다
    public List<ArcadeRecordResponse> getMyRecords(Long memberId) {
        Map<ArcadeGame, ArcadeRecord> records = arcadeRecordRepository.findAllByMemberId(memberId).stream()
                .collect(Collectors.toMap(ArcadeRecord::getGame, Function.identity()));
        return Arrays.stream(ArcadeGame.values())
                .map(game -> records.containsKey(game)
                        ? arcadeRecordMapper.toResponse(records.get(game))
                        : arcadeRecordMapper.toEmptyResponse(game))
                .toList();
    }

    @Transactional
    public ArcadeRecordSaveResponse saveRecord(Long memberId, ArcadeRecordRequest request) {
        ArcadeGame game = request.getGame();
        validateScore(game, request.getScore());
        createIfAbsent(memberId, game);
        ArcadeRecord record = arcadeRecordRepository
                .findByMemberIdAndGameForUpdate(memberId, game)
                .orElseThrow();
        boolean newBest = record.addPlay(request.getScore(), request.getElapsedMs(), LocalDateTime.now());
        return new ArcadeRecordSaveResponse(arcadeRecordMapper.toResponse(record), newBest);
    }

    private void validateScore(ArcadeGame game, int score) {
        if (!game.isValidScore(score)) {
            throw new BusinessException(ErrorCode.ARCADE_SCORE_OUT_OF_RANGE_EXCEPTION);
        }
    }

    private void createIfAbsent(Long memberId, ArcadeGame game) {
        if (arcadeRecordRepository.existsByMemberIdAndGame(memberId, game)) {
            return;
        }
        try {
            arcadeRecordCreator.create(memberId, game);
        } catch (DataIntegrityViolationException alreadyCreated) {
            // 동시에 끝난 같은 게임의 다른 판이 먼저 만들었다. 그 행을 쓴다
        }
    }
}
