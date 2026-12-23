package grep.teum.domain.game.arcade.dto.response;

// 판을 남긴 뒤의 내 기록. newBest면 이번 판이 최고 기록이 됐다
public record ArcadeRecordSaveResponse(ArcadeRecordResponse record, boolean newBest) {}
