package grep.teum.domain.game.omok.dto;

import grep.teum.domain.game.omok.dto.response.OmokGameResponse;

/**
 * 판이 바뀐 뒤 두 사람에게 보낼 것. 판 모양(game)은 판을 잠근 채로 만든 스냅숏이라, 보내는 동안 다른 스레드가 판을 바꿔도 섞이지 않는다.
 */
public record OmokBoardResult(Long blackMemberId, Long whiteMemberId, OmokGameResponse game) {}
