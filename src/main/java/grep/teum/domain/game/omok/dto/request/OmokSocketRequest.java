package grep.teum.domain.game.omok.dto.request;

// 오목 소켓 요청
// Integer 타입을 사용하는 이유는 null 값이 가능하기 때문
// friendId는 친구 대국 초대·수락·거절의 상대 회원 번호
public record OmokSocketRequest(String type, Integer row, Integer col, Long friendId) {}
