package com.readme.domain.keyword.repository;

import com.readme.domain.keyword.entity.Keyword;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface KeywordRepository extends JpaRepository<Keyword, Long> {

    @Query("select k from Keyword k left join fetch k.aliases")
    List<Keyword> findAllWithAliases();
}
