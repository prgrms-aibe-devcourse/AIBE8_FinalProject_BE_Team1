package grep.teum.domain.game.omok.service;

import grep.teum.domain.game.omok.dto.OmokBoardResult;
import grep.teum.domain.game.omok.enums.GameStatus;
import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.omok.mapper.OmokMapper;
import grep.teum.domain.game.omok.repository.OmokGameRepository;
import grep.teum.domain.game.record.service.GameRecordService;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OmokBattleService {

    private final OmokGameRepository omokGameRepository;
    private final OmokMapper omokMapper;
    private final GameRecordService gameRecordService;

    public OmokBoardResult move(Long memberId, Integer row, Integer col) {
        return changeGame(memberId, game -> {
            // row, col 값이 유효한지 확인
            if (row == null || col == null) {
                throw new BusinessException(ErrorCode.OMOK_OUT_OF_BOARD_EXCEPTION);
            }
            Stone stone = game.stoneOf(memberId);
            game.place(stone, row, col, Instant.now());
        });
    }

    // 보낸 사람이 지고 상대가 이긴다. 끝났으므로 두 사람의 대국 중 기록을 지운다
    public OmokBoardResult resign(Long memberId) {
        return changeGame(memberId, game -> game.resignBy(memberId));
    }

    // 마지막 수를 둔 사람이 상대에게 무르기를 요청한다. 판에 요청이 담겨 두 사람에게 간다
    public OmokBoardResult requestUndo(Long memberId) {
        return changeGame(memberId, game -> game.requestUndo(memberId));
    }

    // 요청받은 사람이 수락하면 요청한 사람의 마지막 수를 빼고 그 사람 차례로 되돌린다
    public OmokBoardResult acceptUndo(Long memberId) {
        return changeGame(memberId, game -> game.acceptUndo(memberId, Instant.now()));
    }

    public OmokBoardResult rejectUndo(Long memberId) {
        return changeGame(memberId, game -> game.rejectUndo(memberId));
    }

    // 회원의 진행 중 판을 잠그고 바꾼 뒤, 끝났으면 기록을 지우고 보낼 판을 잠근 채로 만든다.
    // 돌 두기·기권·무르기·시간 초과가 모두 같은 판 잠금을 써서 서로 끼어들지 못한다
    private OmokBoardResult changeGame(Long memberId, Consumer<OmokGame> change) {
        OmokGame game = findPlayingGame(memberId);
        synchronized (game) {
            change.accept(game);
            endIfOver(game);
            return toResult(game);
        }
    }

    /**
     * 마감이 지난 판마다 지금 차례인 사람의 시간 초과로 처리한다.
     *
     * @return 시간 초과로 바뀐 판. 두 사람에게 새 판을 보내야 한다
     */
    public List<OmokBoardResult> timeOutExpiredGames(Instant now) {
        List<OmokBoardResult> changed = new ArrayList<>();
        for (OmokGame game : omokGameRepository.findAll()) {
            // 마감이 남은 판은 잠그지 않고 넘어간다
            if (!game.isExpired(now)) {
                continue;
            }
            synchronized (game) {
                // 위에서 확인한 뒤 잠그기 전에 돌을 뒀으면 마감이 늘어나 있다. 잠근 채로 다시 확인한다
                if (game.timeOutIfExpired(now)) {
                    endIfOver(game);
                    changed.add(toResult(game));
                }
            }
        }
        return changed;
    }

    // 회원이 지금 두고 있는 판. 대국 중이 아니면(끝난 판 포함) 예외
    private OmokGame findPlayingGame(Long memberId) {
        String gameId = omokGameRepository
                .findGameIdByMemberId(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OMOK_NOT_PLAYING_EXCEPTION));
        return omokGameRepository
                .findById(gameId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OMOK_GAME_NOT_FOUND_EXCEPTION));
    }

    // 판 모양은 잠근 채로 불러야 한다. 잠금 밖에서 만들면 다른 스레드가 바꾸는 중인 판을 읽는다
    private OmokBoardResult toResult(OmokGame game) {
        return new OmokBoardResult(game.getBlackMemberId(), game.getWhiteMemberId(), omokMapper.toResponse(game));
    }

    // 판이 끝났으면 흑, 백 회원의 대국 중 기록을 지우고 전적에 남긴다.
    // 끝난 판은 대국 중 기록이 없어 다시 바뀌지 않으므로 판마다 한 번만 남는다
    private void endIfOver(OmokGame game) {
        if (game.getStatus() != GameStatus.PLAYING) {
            omokGameRepository.deleteMember(game.getBlackMemberId());
            omokGameRepository.deleteMember(game.getWhiteMemberId());
            gameRecordService.save(game);
        }
    }
}
