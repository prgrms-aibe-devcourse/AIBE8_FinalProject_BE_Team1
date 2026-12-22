package grep.teum.domain.game.record.dto;

// 랭킹 한 줄. 저장소가 전체 랭킹에서 순위(ranking)까지 매겨서 준다
public interface OmokRankRow {

    Long getMemberId();

    int getScore();

    int getWinCount();

    int getLoseCount();

    int getDrawCount();

    int getWinStreak();

    long getRanking();
}
