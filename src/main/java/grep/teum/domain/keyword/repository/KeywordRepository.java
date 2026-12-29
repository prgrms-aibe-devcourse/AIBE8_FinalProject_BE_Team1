package grep.teum.domain.keyword.repository;

import grep.teum.domain.keyword.entity.Keyword;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface KeywordRepository extends JpaRepository<Keyword, Long> {

    @Query("select k from Keyword k left join fetch k.aliases")
    List<Keyword> findAllWithAliases();

    @Query("select distinct k from Keyword k left join k.aliases a"
            + " where k.normalizedWord = :normalizedWord or a = :normalizedWord")
    Optional<Keyword> findByWord(String normalizedWord);
}
