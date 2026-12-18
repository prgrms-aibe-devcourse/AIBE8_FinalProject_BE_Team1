package com.readme.domain.keyword.repository;

import com.readme.domain.keyword.entity.Keyword;
import com.readme.domain.keyword.enums.KeywordType;
import com.readme.domain.news.enums.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface KeywordRepository extends JpaRepository<Keyword, Long> {

    @Query("select k from Keyword k left join fetch k.aliases")
    List<Keyword> findAllWithAliases();

    @Query("select k.displayWord from Keyword k where k.type = :type and k.category = :category order by k.id")
    List<String> findDisplayWords(KeywordType type, Category category);

    @Query("select distinct k from Keyword k left join k.aliases a"
            + " where k.normalizedWord = :normalizedWord or a = :normalizedWord")
    Optional<Keyword> findByWord(String normalizedWord);
}
