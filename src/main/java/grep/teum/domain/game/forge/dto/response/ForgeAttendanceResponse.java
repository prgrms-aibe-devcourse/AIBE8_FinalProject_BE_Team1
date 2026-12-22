package grep.teum.domain.game.forge.dto.response;

// 출석 결과. reward는 이번에 받은 골드(7일째면 보너스 포함), gold는 받은 뒤 가진 골드
public record ForgeAttendanceResponse(long reward, int attendanceStreak, long gold) {}
