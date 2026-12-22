package grep.teum.domain.game.forge.dto;

// 무기 랭킹 한 줄 (대표 무기). 저장소가 전체 랭킹에서 순위(ranking)까지 매겨서 준다. kind·rarity는 enum 이름
public interface ForgeRankRow {

    Long getMemberId();

    String getKind();

    String getRarity();

    int getLevel();

    int getPower();

    long getRanking();
}
