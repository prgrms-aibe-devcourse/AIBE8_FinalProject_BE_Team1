package com.readme.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.readme.domain.job.dto.CollectedHnJobPosting;
import com.readme.domain.job.dto.HnJobPostingSaveResult;
import com.readme.domain.job.entity.HnJobPosting;
import com.readme.domain.job.repository.HnJobPostingRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class HnJobPostingServiceTest {

    private static final LocalDateTime POSTED_AT = LocalDateTime.of(2026, 12, 15, 9, 0);

    @Autowired
    private HnJobPostingService hnJobPostingService;

    @Autowired
    private HnJobPostingRepository hnJobPostingRepository;

    // 삭제가 테이블 전체를 보므로 다른 데이터가 섞이지 않게 비우고 시작한다 (테스트 트랜잭션이 끝나면 되돌아간다)
    @BeforeEach
    void clear() {
        hnJobPostingRepository.deleteAllInBatch();
    }

    @Test
    void 새_글을_저장한다() {
        HnJobPostingSaveResult result = hnJobPostingService.createPostings(List.of(posting(700001L)));

        assertThat(result).isEqualTo(new HnJobPostingSaveResult(1, 0));
        HnJobPosting saved = getPosting(700001L);
        assertThat(saved.getTitle()).isEqualTo("채용 700001");
        assertThat(saved.getLink()).isEqualTo("https://example.com/jobs/700001");
        assertThat(saved.getPostedAt()).isEqualTo(POSTED_AT);
    }

    @Test
    void 이미_저장된_번호와_한_목록_안에서_또_나온_번호는_중복으로_센다() {
        hnJobPostingService.createPostings(List.of(posting(700002L)));

        HnJobPostingSaveResult result =
                hnJobPostingService.createPostings(List.of(posting(700002L), posting(700003L), posting(700003L)));

        assertThat(result).isEqualTo(new HnJobPostingSaveResult(1, 2));
        assertThat(hnJobPostingRepository.findAllByHnIdIn(List.of(700002L, 700003L)))
                .hasSize(2);
    }

    @Test
    void 링크가_없으면_HN_글_주소를_쓴다() {
        hnJobPostingService.createPostings(List.of(new CollectedHnJobPosting(700004L, "채용", null, POSTED_AT)));

        assertThat(getPosting(700004L).getLink()).isEqualTo("https://news.ycombinator.com/item?id=700004");
    }

    @Test
    void 이미_저장된_번호만_찾는다() {
        hnJobPostingService.createPostings(List.of(posting(700005L)));

        assertThat(hnJobPostingService.findSavedHnIds(List.of(700005L, 700006L)))
                .containsExactly(700005L);
        assertThat(hnJobPostingService.findSavedHnIds(List.of())).isEmpty();
    }

    @Test
    void 목록에_없는_글을_지운다() {
        hnJobPostingService.createPostings(List.of(posting(700007L), posting(700008L)));

        int deletedCount = hnJobPostingService.deleteUnlistedPostings(List.of(700007L, 799999L));

        assertThat(deletedCount).isEqualTo(1);
        assertThat(hnJobPostingRepository.findAllByHnIdIn(List.of(700007L, 700008L)))
                .extracting(HnJobPosting::getHnId)
                .containsExactly(700007L);
    }

    @Test
    void 받은_목록이_비었으면_지우지_않는다() {
        hnJobPostingService.createPostings(List.of(posting(700009L)));

        assertThat(hnJobPostingService.deleteUnlistedPostings(List.of())).isZero();
        assertThat(hnJobPostingRepository.findAllByHnIdIn(List.of(700009L))).hasSize(1);
    }

    private CollectedHnJobPosting posting(long hnId) {
        return new CollectedHnJobPosting(hnId, "채용 " + hnId, "https://example.com/jobs/" + hnId, POSTED_AT);
    }

    private HnJobPosting getPosting(long hnId) {
        return hnJobPostingRepository.findAllByHnIdIn(List.of(hnId)).getFirst();
    }
}
