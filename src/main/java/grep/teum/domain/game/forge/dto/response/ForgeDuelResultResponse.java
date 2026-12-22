package grep.teum.domain.game.forge.dto.response;

// 결투를 마친 결과. gold는 보상을 받은 뒤 가진 골드, remainingDuels는 오늘 더 신청할 수 있는 결투 수
public record ForgeDuelResultResponse(ForgeDuelResponse duel, long gold, int remainingDuels) {}
