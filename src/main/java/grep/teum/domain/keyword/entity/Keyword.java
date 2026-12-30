package grep.teum.domain.keyword.entity;

import static grep.teum.domain.news.enums.Category.ETC;

import grep.teum.domain.keyword.enums.KeywordOrigin;
import grep.teum.domain.keyword.enums.KeywordType;
import grep.teum.domain.news.enums.Category;
import grep.teum.global.entity.BaseEntity;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import jakarta.persistence.*;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_keyword_normalized_word", columnNames = "normalized_word"))
public class Keyword extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String displayWord;

    @Column(nullable = false, length = 50)
    private String normalizedWord;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private KeywordType type;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)", nullable = false)
    private KeywordOrigin origin;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(20)")
    private Category category;

    @ElementCollection
    @CollectionTable(
            name = "keyword_alias",
            joinColumns = @JoinColumn(name = "keyword_id"),
            uniqueConstraints = @UniqueConstraint(name = "uk_keyword_alias_alias", columnNames = "alias"))
    @Column(name = "alias", nullable = false, length = 50)
    private final Set<String> aliases = new HashSet<>();

    public Keyword(String word, KeywordType type, Category category) {
        if (category == ETC) {
            throw new BusinessException(ErrorCode.KEYWORD_CATEGORY_NOT_ALLOWED_EXCEPTION);
        }
        this.displayWord = word.strip();
        this.normalizedWord = normalize(word);
        this.type = type;
        this.origin = KeywordOrigin.SYSTEM;
        this.category = category;
    }

    public static String normalize(String value) {
        return value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    public boolean isUserAdded() {
        return origin == KeywordOrigin.USER;
    }

    public void addAlias(String alias) {
        aliases.add(normalize(alias));
    }

    public Set<String> getAliases() {
        return Collections.unmodifiableSet(aliases);
    }
}
