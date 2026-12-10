package com.readme.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.techfeed.dto.CollectedHnItem;
import com.readme.domain.techfeed.dto.HnItemSaveResult;
import com.readme.domain.techfeed.dto.RankedHnItem;
import com.readme.domain.techfeed.entity.HnItem;
import com.readme.domain.techfeed.repository.HnItemRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class HnItemServiceTest {

    // HnItemService의 최신 목록 개수와 같다
    private static final int LATEST_ITEM_COUNT = 30;
    private static final LocalDateTime POSTED_AT = LocalDateTime.of(2026, 12, 7, 9, 0);

    @Autowired
    private HnItemService hnItemService;

    @Autowired
    private HnItemRepository hnItemRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 새_글을_저장하면_저장_건수와_순위가_돌아온다() {
        HnItemSaveResult result = hnItemService.createItems(top(800001L, 800002L), List.of(collected(800003L)));
        flushAndClear();

        assertThat(result).isEqualTo(new HnItemSaveResult(3, 0));
        HnItem first = getItem(800001L);
        assertThat(first.getTitle()).isEqualTo("글 800001");
        assertThat(first.getLink()).isEqualTo("https://example.com/800001");
        assertThat(first.getDiscussionLink()).isEqualTo("https://news.ycombinator.com/item?id=800001");
        assertThat(first.getPostedAt()).isEqualTo(POSTED_AT);
        assertThat(first.getTopRank()).isEqualTo(1);
        assertThat(first.getCreatedAt()).isNotNull();
        assertThat(getItem(800002L).getTopRank()).isEqualTo(2);
        assertThat(getItem(800003L).getTopRank()).isNull();
    }

    @Test
    void 이미_저장된_hnId는_새로_저장하지_않고_중복으로_센다() {
        hnItemService.createItems(List.of(), List.of(collected(800011L)));
        flushAndClear();

        HnItemSaveResult result = hnItemService.createItems(List.of(), List.of(collected(800011L), collected(800012L)));
        flushAndClear();

        assertThat(result).isEqualTo(new HnItemSaveResult(1, 1));
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(800011L, 800012L))).hasSize(2);
    }

    @Test
    void 최신글로만_있던_글이_다음_수집에서_인기글이_되면_순위가_들어간다() {
        hnItemService.createItems(List.of(), List.of(collected(800021L)));
        flushAndClear();

        HnItemSaveResult result = hnItemService.createItems(top(800021L), List.of());
        flushAndClear();

        assertThat(result).isEqualTo(new HnItemSaveResult(0, 1));
        assertThat(getItem(800021L).getTopRank()).isEqualTo(1);
    }

    @Test
    void 인기글_순위에서_빠진_글은_순위가_비워진다() {
        hnItemService.createItems(top(800031L, 800032L), List.of());
        flushAndClear();

        hnItemService.createItems(top(800032L, 800033L), List.of());
        flushAndClear();

        assertThat(getItem(800031L).getTopRank()).isNull();
        assertThat(getItem(800032L).getTopRank()).isEqualTo(1);
        assertThat(getItem(800033L).getTopRank()).isEqualTo(2);
    }

    @Test
    void 인기글과_최신글에_모두_있는_글은_한_건만_저장되고_순위를_가진다() {
        HnItemSaveResult result = hnItemService.createItems(top(800041L), List.of(collected(800041L)));
        flushAndClear();

        assertThat(result).isEqualTo(new HnItemSaveResult(1, 1));
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(800041L))).hasSize(1);
        assertThat(getItem(800041L).getTopRank()).isEqualTo(1);
    }

    @Test
    void 인기글_목록이_비어_있으면_기존_순위를_그대로_둔다() {
        hnItemService.createItems(top(800051L), List.of());
        flushAndClear();

        hnItemService.createItems(List.of(), List.of(collected(800052L)));
        flushAndClear();

        assertThat(getItem(800051L).getTopRank()).isEqualTo(1);
    }

    @Test
    void 인기글_자리가_비어도_받은_순위를_그대로_저장한다() {
        hnItemService.createItems(
                List.of(new RankedHnItem(1, collected(800081L)), new RankedHnItem(3, collected(800083L))), List.of());
        flushAndClear();

        assertThat(getItem(800081L).getTopRank()).isEqualTo(1);
        assertThat(getItem(800083L).getTopRank()).isEqualTo(3);
    }

    @Test
    void 원문_url이_없는_글은_토론_링크로_연결한다() {
        hnItemService.createItems(List.of(), List.of(new CollectedHnItem(800061L, "Ask HN: 질문", null, POSTED_AT)));
        flushAndClear();

        assertThat(getItem(800061L).getLink()).isEqualTo("https://news.ycombinator.com/item?id=800061");
    }

    @Test
    void 두_목록이_모두_비어_있으면_아무것도_저장하지_않는다() {
        HnItemSaveResult result = hnItemService.createItems(List.of(), List.of());

        assertThat(result).isEqualTo(new HnItemSaveResult(0, 0));
    }

    @Test
    void 같은_hnId는_두_번_저장되지_않는다() {
        hnItemRepository.saveAndFlush(new HnItem(800071L, "글", "https://example.com", POSTED_AT, null));

        assertThatThrownBy(() ->
                        hnItemRepository.saveAndFlush(new HnItem(800071L, "글", "https://example.com", POSTED_AT, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 정리할_때_순위가_있는_글은_오래됐어도_남는다() {
        hnItemRepository.deleteAllInBatch();
        saveItems(800101L, LATEST_ITEM_COUNT + 1);
        saveItem(800100L, POSTED_AT.minusYears(1), 1);
        flushAndClear();

        hnItemService.deleteHiddenItems();
        flushAndClear();

        assertThat(hnItemRepository.findAllByHnIdIn(List.of(800100L))).hasSize(1);
    }

    @Test
    void 정리할_때_최신_30개_안의_글은_순위가_없어도_남는다() {
        hnItemRepository.deleteAllInBatch();
        saveItems(800201L, LATEST_ITEM_COUNT);
        flushAndClear();

        int deletedCount = hnItemService.deleteHiddenItems();
        flushAndClear();

        assertThat(deletedCount).isZero();
        assertThat(hnItemRepository.count()).isEqualTo(LATEST_ITEM_COUNT);
    }

    @Test
    void 정리할_때_순위도_없고_최신_30개에도_없는_글은_지워진다() {
        hnItemRepository.deleteAllInBatch();
        saveItems(800301L, LATEST_ITEM_COUNT + 1);
        flushAndClear();

        int deletedCount = hnItemService.deleteHiddenItems();
        flushAndClear();

        // saveItems는 hnId가 작을수록 오래된 글로 저장한다
        assertThat(deletedCount).isEqualTo(1);
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(800301L))).isEmpty();
        assertThat(hnItemRepository.count()).isEqualTo(LATEST_ITEM_COUNT);
    }

    @Test
    void 정리할_글이_하나도_없으면_0을_돌려준다() {
        hnItemRepository.deleteAllInBatch();

        assertThat(hnItemService.deleteHiddenItems()).isZero();
    }

    // 첫 hnId부터 1분씩 늦게 올라온 순위 없는 글을 저장한다
    private void saveItems(long firstHnId, int count) {
        IntStream.range(0, count).forEach(index -> saveItem(firstHnId + index, POSTED_AT.plusMinutes(index), null));
    }

    private void saveItem(Long hnId, LocalDateTime postedAt, Integer topRank) {
        hnItemRepository.save(new HnItem(hnId, "글 " + hnId, "https://example.com/" + hnId, postedAt, topRank));
    }

    // 넘긴 순서대로 1위부터 순위를 붙인다
    private List<RankedHnItem> top(Long... hnIds) {
        return IntStream.range(0, hnIds.length)
                .mapToObj(index -> new RankedHnItem(index + 1, collected(hnIds[index])))
                .toList();
    }

    private CollectedHnItem collected(Long hnId) {
        return new CollectedHnItem(hnId, "글 " + hnId, "https://example.com/" + hnId, POSTED_AT);
    }

    private HnItem getItem(Long hnId) {
        return hnItemRepository.findAllByHnIdIn(List.of(hnId)).getFirst();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
