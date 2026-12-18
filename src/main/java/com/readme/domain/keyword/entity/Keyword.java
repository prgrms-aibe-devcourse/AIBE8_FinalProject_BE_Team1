package com.readme.domain.keyword.entity;

import static com.readme.domain.news.enums.Category.ETC;

import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.news.enums.Category;
import com.readme.global.entity.BaseEntity;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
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
        this.category = category;
    }

    public static String normalize(String value) {
        return value.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    public void addAlias(String alias) {
        aliases.add(normalize(alias));
    }

    public Set<String> getAliases() {
        return Collections.unmodifiableSet(aliases);
    }
}
