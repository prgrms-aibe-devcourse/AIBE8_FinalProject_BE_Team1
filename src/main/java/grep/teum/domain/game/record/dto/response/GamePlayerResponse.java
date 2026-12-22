package grep.teum.domain.game.record.dto.response;

import grep.teum.domain.game.record.enums.OmokTier;

// 대국자 한 사람의 닉네임과 전적·점수·티어·연승(지금, 최고). 탈퇴한 회원이면 nickname이 null
public record GamePlayerResponse(
        String nickname,
        int score,
        OmokTier tier,
        long wins,
        long losses,
        long draws,
        int winStreak,
        int bestWinStreak) {}
