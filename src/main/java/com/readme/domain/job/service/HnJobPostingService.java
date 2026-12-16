package com.readme.domain.job.service;

import com.readme.domain.job.dto.CollectedHnJobPosting;
import com.readme.domain.job.dto.HnJobPostingSaveResult;
import com.readme.domain.job.entity.HnJobPosting;
import com.readme.domain.job.repository.HnJobPostingRepository;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HnJobPostingService {

    private final HnJobPostingRepository hnJobPostingRepository;

    // 수집기가 이미 저장한 글의 상세를 다시 부르지 않게 한다. 채용 글은 올린 뒤 바뀌는 값을 저장하지 않는다
    public Set<Long> findSavedHnIds(Collection<Long> hnIds) {
        if (hnIds.isEmpty()) {
            return Set.of();
        }
        return hnJobPostingRepository.findAllByHnIdIn(hnIds).stream()
                .map(HnJobPosting::getHnId)
                .collect(Collectors.toSet());
    }

    /**
     * 새 글만 저장한다. 이미 저장된 글 번호와 한 목록 안에서 또 나온 번호는 중복으로 센다.
     */
    @Transactional
    public HnJobPostingSaveResult createPostings(List<CollectedHnJobPosting> postings) {
        Map<Long, CollectedHnJobPosting> postingsByHnId = new LinkedHashMap<>();
        postings.forEach(posting -> postingsByHnId.putIfAbsent(posting.hnId(), posting));
        Set<Long> savedHnIds = findSavedHnIds(postingsByHnId.keySet());

        List<HnJobPosting> newPostings = postingsByHnId.values().stream()
                .filter(posting -> !savedHnIds.contains(posting.hnId()))
                .map(posting -> new HnJobPosting(posting.hnId(), posting.title(), posting.link(), posting.postedAt()))
                .toList();
        int savedCount = hnJobPostingRepository.saveAll(newPostings).size();
        return new HnJobPostingSaveResult(savedCount, postings.size() - savedCount);
    }

    /**
     * HN 채용 글 번호 목록에 없는 글을 지운다. (채용공고 정책 POL-JOB-21)
     * 수집기가 번호 목록을 끝까지 받았을 때만 부른다.
     */
    @Transactional
    public int deleteUnlistedPostings(Collection<Long> listedHnIds) {
        // 받은 목록이 비었으면 지우지 않는다. 빈 not in ()을 보내면 전부 지워진다
        if (listedHnIds.isEmpty()) {
            return 0;
        }
        return hnJobPostingRepository.deleteAllByHnIdNotIn(listedHnIds);
    }
}
