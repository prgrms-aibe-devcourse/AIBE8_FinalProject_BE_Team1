package grep.teum.domain.keyword.repository;

import grep.teum.domain.keyword.entity.Keyword;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface KeywordRepository extends JpaRepository<Keyword, Long> {

    @Query("select k from Keyword k left join fetch k.aliases")
    List<Keyword> findAllWithAliases();

    @Query("select distinct k from Keyword k left join k.aliases a"
            + " where k.normalizedWord = :normalizedWord or a = :normalizedWord")
    Optional<Keyword> findByWord(String normalizedWord);

    @Modifying
    @Query(value = """
            insert into keyword (display_word, normalized_word, type, origin, created_at, updated_at)
            values (:displayWord, :normalizedWord, 'MATCH', 'USER', :now, :now)
            on duplicate key update updated_at = updated_at + interval 1 microsecond""", nativeQuery = true)
    int createUserKeywordIfAbsent(String displayWord, String normalizedWord, LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select k from Keyword k where k.normalizedWord = :normalizedWord")
    Optional<Keyword> findByNormalizedWordForUpdate(String normalizedWord);
}
