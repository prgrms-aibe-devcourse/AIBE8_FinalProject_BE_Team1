package grep.teum.domain.game.record.dto;

// 한 회원의 전적. 저장소가 한 번의 조회로 센다
public record GameRecordCount(long wins, long losses, long draws) {}
