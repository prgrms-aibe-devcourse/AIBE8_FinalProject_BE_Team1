package grep.teum.domain.news.repository;

import grep.teum.domain.news.entity.NewsDataCollectDetail;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NewsDataCollectDetailRepository extends JpaRepository<NewsDataCollectDetail, Long> {

    List<NewsDataCollectDetail> findAllByOrderByIdDesc(Limit limit);
}
