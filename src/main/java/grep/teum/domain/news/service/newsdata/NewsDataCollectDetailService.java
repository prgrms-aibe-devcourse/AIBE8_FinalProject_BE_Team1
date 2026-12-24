package grep.teum.domain.news.service.newsdata;

import grep.teum.domain.news.dto.newsdata.NewsDataCategoryResult;
import grep.teum.domain.news.dto.response.NewsDataCollectDetailResponse;
import grep.teum.domain.news.entity.NewsDataCollectDetail;
import grep.teum.domain.news.mapper.NewsMapper;
import grep.teum.domain.news.repository.NewsDataCollectDetailRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NewsDataCollectDetailService {

    private static final int RECENT_DETAIL_COUNT = 50;

    private final NewsDataCollectDetailRepository newsDataCollectDetailRepository;
    private final NewsMapper newsMapper;

    @Transactional
    public void record(Long collectLogId, NewsDataCategoryResult result) {
        newsDataCollectDetailRepository.save(newsMapper.toCollectDetail(collectLogId, result));
    }

    public List<NewsDataCollectDetailResponse> getRecentDetails() {
        List<NewsDataCollectDetail> details =
                newsDataCollectDetailRepository.findAllByOrderByIdDesc(Limit.of(RECENT_DETAIL_COUNT));
        return newsMapper.toCollectDetailResponseList(details);
    }
}
