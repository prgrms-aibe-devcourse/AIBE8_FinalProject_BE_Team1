package com.readme.domain.techfeed.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.readme.domain.keyword.service.KeywordService;
import com.readme.domain.techfeed.dto.CollectedHnItem;
import com.readme.domain.techfeed.dto.HnItemSaveResult;
import com.readme.domain.techfeed.dto.HnTopRank;
import com.readme.domain.techfeed.entity.HnItem;
import com.readme.domain.techfeed.entity.HnItemTag;
import com.readme.domain.techfeed.repository.HnItemRepository;
import com.readme.domain.techfeed.repository.HnItemTagRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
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
    private static final int LATEST_ITEM_COUNT = 50;
    private static final LocalDateTime POSTED_AT = LocalDateTime.of(2026, 12, 7, 9, 0);

    @Autowired
    private HnItemService hnItemService;

    @Autowired
    private HnItemRepository hnItemRepository;

    @Autowired
    private HnItemTagRepository hnItemTagRepository;

    @Autowired
    private KeywordService keywordService;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 새_글을_저장하면_저장_건수와_순위가_돌아온다() {
        HnItemSaveResult result = hnItemService.createItems(ranks(800001L, 800002L), items(800001L, 800002L, 800003L));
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

        // 수집기는 이미 저장한 글의 상세를 부르지 않아서 새 글 목록 없이 순위만 넘긴다
        HnItemSaveResult result = hnItemService.createItems(ranks(800021L), List.of());
        flushAndClear();

        assertThat(result).isEqualTo(new HnItemSaveResult(0, 0));
        assertThat(getItem(800021L).getTopRank()).isEqualTo(1);
    }

    @Test
    void 인기글_순위에서_빠진_글은_순위가_비워진다() {
        hnItemService.createItems(ranks(800031L, 800032L), items(800031L, 800032L));
        flushAndClear();

        hnItemService.createItems(ranks(800032L, 800033L), items(800033L));
        flushAndClear();

        assertThat(getItem(800031L).getTopRank()).isNull();
        assertThat(getItem(800032L).getTopRank()).isEqualTo(1);
        assertThat(getItem(800033L).getTopRank()).isEqualTo(2);
    }

    @Test
    void 새_글_목록에_같은_hnId가_두_번_있으면_한_건만_저장되고_중복으로_센다() {
        HnItemSaveResult result = hnItemService.createItems(ranks(800041L), items(800041L, 800041L));
        flushAndClear();

        assertThat(result).isEqualTo(new HnItemSaveResult(1, 1));
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(800041L))).hasSize(1);
        assertThat(getItem(800041L).getTopRank()).isEqualTo(1);
    }

    @Test
    void 인기글_목록이_비어_있으면_기존_순위를_그대로_둔다() {
        hnItemService.createItems(ranks(800051L), items(800051L));
        flushAndClear();

        hnItemService.createItems(List.of(), List.of(collected(800052L)));
        flushAndClear();

        assertThat(getItem(800051L).getTopRank()).isEqualTo(1);
    }

    @Test
    void 인기글_자리가_비어도_받은_순위를_그대로_저장한다() {
        hnItemService.createItems(
                List.of(new HnTopRank(800081L, 1), new HnTopRank(800083L, 3)), items(800081L, 800083L));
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
        clearItems();
        saveItems(800101L, LATEST_ITEM_COUNT + 1);
        saveItem(800100L, POSTED_AT.minusYears(1), 1);
        flushAndClear();

        hnItemService.deleteHiddenItems();
        flushAndClear();

        assertThat(hnItemRepository.findAllByHnIdIn(List.of(800100L))).hasSize(1);
    }

    @Test
    void 정리할_때_최신_50개_안의_글은_순위가_없어도_남는다() {
        clearItems();
        saveItems(800201L, LATEST_ITEM_COUNT);
        flushAndClear();

        int deletedCount = hnItemService.deleteHiddenItems();
        flushAndClear();

        assertThat(deletedCount).isZero();
        assertThat(hnItemRepository.count()).isEqualTo(LATEST_ITEM_COUNT);
    }

    @Test
    void 정리할_때_순위도_없고_최신_50개에도_없는_글은_지워진다() {
        clearItems();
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
        clearItems();

        assertThat(hnItemService.deleteHiddenItems()).isZero();
    }

    @Test
    void 제목에_키워드가_있으면_새_글을_저장할_때_태그가_생긴다() {
        hnItemService.createItems(List.of(), List.of(titled(800501L, "Kubernetes 1.32 released", POSTED_AT)));
        flushAndClear();

        assertThat(keywordIdsOf(800501L))
                .isNotEmpty()
                .isEqualTo(
                        keywordService.match("Kubernetes 1.32 released", null).keywordIds());
    }

    @Test
    void 제목에_키워드가_없으면_태그가_없다() {
        hnItemService.createItems(List.of(), List.of(titled(800502L, "Show HN: my weekend project", POSTED_AT)));
        flushAndClear();

        assertThat(keywordIdsOf(800502L)).isEmpty();
    }

    @Test
    void 이미_저장된_글은_다시_받아도_태그를_다시_만들지_않는다() {
        CollectedHnItem item = titled(800503L, "Kubernetes 1.32 released", POSTED_AT);
        hnItemService.createItems(List.of(), List.of(item));
        flushAndClear();
        int tagCount = keywordIdsOf(800503L).size();

        hnItemService.createItems(List.of(new HnTopRank(800503L, 1)), List.of(item));
        flushAndClear();

        assertThat(keywordIdsOf(800503L)).hasSize(tagCount);
    }

    @Test
    void 정리할_때_태그가_있는_글도_태그와_함께_지워진다() {
        clearItems();
        hnItemService.createItems(
                List.of(), List.of(titled(800600L, "Kubernetes 1.32 released", POSTED_AT.minusDays(1))));
        saveItems(800601L, LATEST_ITEM_COUNT);
        flushAndClear();

        int deletedCount = hnItemService.deleteHiddenItems();
        flushAndClear();

        assertThat(deletedCount).isEqualTo(1);
        assertThat(hnItemRepository.findAllByHnIdIn(List.of(800600L))).isEmpty();
        assertThat(hnItemTagRepository.count()).isZero();
    }

    // 태그가 FK로 글을 물고 있어서 태그부터 지운다 (테스트 트랜잭션이 끝나면 되돌아간다)
    private void clearItems() {
        hnItemTagRepository.deleteAllInBatch();
        hnItemRepository.deleteAllInBatch();
    }

    private Set<Long> keywordIdsOf(Long hnId) {
        Long itemId = getItem(hnId).getId();
        return hnItemTagRepository.findAll().stream()
                .filter(tag -> tag.getHnItem().getId().equals(itemId))
                .map(HnItemTag::getKeywordId)
                .collect(Collectors.toSet());
    }

    private CollectedHnItem titled(Long hnId, String title, LocalDateTime postedAt) {
        return new CollectedHnItem(hnId, title, "https://example.com/" + hnId, postedAt);
    }

    // 첫 hnId부터 1분씩 늦게 올라온 순위 없는 글을 저장한다
    private void saveItems(long firstHnId, int count) {
        IntStream.range(0, count).forEach(index -> saveItem(firstHnId + index, POSTED_AT.plusMinutes(index), null));
    }

    private void saveItem(Long hnId, LocalDateTime postedAt, Integer topRank) {
        hnItemRepository.save(new HnItem(hnId, "글 " + hnId, "https://example.com/" + hnId, postedAt, topRank));
    }

    // 넘긴 순서대로 1위부터 순위를 붙인다
    private List<HnTopRank> ranks(Long... hnIds) {
        return IntStream.range(0, hnIds.length)
                .mapToObj(index -> new HnTopRank(hnIds[index], index + 1))
                .toList();
    }

    private List<CollectedHnItem> items(Long... hnIds) {
        return Arrays.stream(hnIds).map(this::collected).toList();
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
