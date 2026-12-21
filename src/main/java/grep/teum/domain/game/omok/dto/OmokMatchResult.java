package grep.teum.domain.game.omok.dto;

import grep.teum.domain.game.omok.service.OmokGame;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;

/**
 * 매칭으로 만든 판과 두 대국자의 닉네임·전적 (이 판을 두기 전 기준). MATCHED로 두 사람에게 보낸다.
 */
public record OmokMatchResult(OmokGame game, GamePlayerResponse black, GamePlayerResponse white) {}
