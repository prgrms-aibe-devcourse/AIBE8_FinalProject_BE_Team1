package grep.teum.domain.game.omok.dto.response;

import grep.teum.domain.game.omok.enums.Stone;
import grep.teum.domain.game.record.dto.response.GamePlayerResponse;

// 오목 소켓 이어 두기 응답. 대국 중에 다시 접속한 회원에게 내 색, 두 대국자, 판 전체를 보낸다 (새로고침해도 판을 다시 그린다)
// friendId는 친구 대국일 때만 상대의 회원 번호, 아니면 null
public record OmokSocketResumeResponse(
        String type,
        Stone stone,
        GamePlayerResponse black,
        GamePlayerResponse white,
        Long friendId,
        OmokGameResponse game) {}
