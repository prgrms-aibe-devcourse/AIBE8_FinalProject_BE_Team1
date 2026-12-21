package grep.teum.domain.news.repository;

import grep.teum.domain.news.entity.NewsEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NewsEventRepository extends JpaRepository<NewsEvent, Long> {}
