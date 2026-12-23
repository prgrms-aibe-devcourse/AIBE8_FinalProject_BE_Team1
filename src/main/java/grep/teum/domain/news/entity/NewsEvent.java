package grep.teum.domain.news.entity;

import grep.teum.domain.news.enums.Block;
import grep.teum.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NewsEvent extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private Block block;

    @Column(name = "rep_nouns", nullable = false, length = 500)
    private String repNouns;

    public NewsEvent(Block block, String repNouns) {
        this.block = block;
        this.repNouns = repNouns;
    }

    public void changeRepNouns(String repNouns) {
        this.repNouns = repNouns;
    }
}
