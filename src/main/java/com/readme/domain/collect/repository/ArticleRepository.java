package com.readme.domain.collect.repository;

import com.readme.domain.collect.entity.Article;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ArticleRepository extends JpaRepository<Article, Long> {

    @Query("select a.guid from Article a where a.sourceId = :sourceId and a.guid in :guids")
    Set<String> findSavedGuids(Long sourceId, List<String> guids);

    boolean existsBySourceIdAndGuid(Long sourceId, String guid);

    boolean existsByLink(String link);

    @Modifying
    @Query("delete from Article a where a.id in :articleIds")
    int deleteAllByIds(List<Long> articleIds);
}
