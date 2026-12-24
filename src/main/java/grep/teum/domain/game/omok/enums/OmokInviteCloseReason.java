package grep.teum.domain.game.omok.enums;

// 초대가 판이 되지 못하고 사라진 이유
public enum OmokInviteCloseReason {
    // 받은 사람이 거절
    REJECTED,
    // 보낸 사람이 취소
    CANCELED,
    // 30초가 지남
    EXPIRED,
    // 둘 중 한 사람이 다른 대국을 시작
    PLAYING,
    // 둘 중 한 사람의 연결이 끊김
    DISCONNECTED
}
