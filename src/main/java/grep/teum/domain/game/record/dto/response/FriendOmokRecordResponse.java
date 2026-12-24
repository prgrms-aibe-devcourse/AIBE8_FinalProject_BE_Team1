package grep.teum.domain.game.record.dto.response;

// 친구 한 명과 둔 친구 대국의 상대 전적. 승·패는 나를 기준으로 센다
public record FriendOmokRecordResponse(Long friendId, long winCount, long loseCount, long drawCount) {}
