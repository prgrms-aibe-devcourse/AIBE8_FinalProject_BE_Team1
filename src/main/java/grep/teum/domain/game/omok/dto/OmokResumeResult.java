package grep.teum.domain.game.omok.dto;

import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;

/**
 * 대국 중에 다시 접속한 회원에게 보낼 것. 내 색(stone)과 판 전체, 두 대국자의 닉네임·전적. RESUMED로 그 회원에게만 보낸다.
 */
public record OmokResumeResult(
        Stone stone, OmokBoardResult board, GamePlayerResponse black, GamePlayerResponse white) {}
