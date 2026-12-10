package com.readme.domain.job.service;

import com.readme.domain.job.dto.CollectedJobPosting;
import com.readme.domain.job.dto.JobPostingSaveResult;
import com.readme.domain.job.entity.JobPosting;
import com.readme.domain.job.repository.JobPostingRepository;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobPostingService {

    private final JobPostingRepository jobPostingRepository;

    /**
     * 같은 출처에서 공고 번호가 같으면 새로 저장하지 않고 바뀐 값만 갱신한다. (채용공고 정책 POL-JOB-13)
     * 목록에 나온 공고는 모두 마지막으로 나온 시각을 이번 시각으로 바꾼다.
     */
    @Transactional
    public JobPostingSaveResult createOrUpdatePostings(Long sourceId, List<CollectedJobPosting> postings) {
        // 빈 in ()을 보내지 않는다
        if (postings.isEmpty()) {
            return new JobPostingSaveResult(0, 0, 0);
        }
        LocalDateTime seenAt = LocalDateTime.now();
        Map<String, CollectedJobPosting> postingsByExternalId = firstByExternalId(postings);
        Map<String, JobPosting> existingByExternalId = findExisting(sourceId, postingsByExternalId);

        int updatedCount = updateExisting(existingByExternalId, postingsByExternalId, seenAt);
        List<CollectedJobPosting> newPostings = postingsByExternalId.values().stream()
                .filter(posting -> !existingByExternalId.containsKey(posting.externalId()))
                .toList();
        int savedCount = saveNew(sourceId, newPostings, seenAt);
        return new JobPostingSaveResult(savedCount, updatedCount, postings.size() - savedCount - updatedCount);
    }

    // 한 목록 안에 같은 번호가 또 나오면 첫 번째만 쓴다
    private Map<String, CollectedJobPosting> firstByExternalId(List<CollectedJobPosting> postings) {
        Map<String, CollectedJobPosting> postingsByExternalId = new LinkedHashMap<>();
        postings.forEach(posting -> postingsByExternalId.putIfAbsent(posting.externalId(), posting));
        return postingsByExternalId;
    }

    private Map<String, JobPosting> findExisting(Long sourceId, Map<String, CollectedJobPosting> postingsByExternalId) {
        return jobPostingRepository.findAllBySourceIdAndExternalIdIn(sourceId, postingsByExternalId.keySet()).stream()
                .collect(Collectors.toMap(JobPosting::getExternalId, Function.identity()));
    }

    private int updateExisting(
            Map<String, JobPosting> existingByExternalId,
            Map<String, CollectedJobPosting> postingsByExternalId,
            LocalDateTime seenAt) {
        int updatedCount = 0;
        for (JobPosting existing : existingByExternalId.values()) {
            CollectedJobPosting posting = postingsByExternalId.get(existing.getExternalId());
            existing.markSeen(seenAt);
            if (!existing.hasSameContent(posting)) {
                existing.updateContent(posting);
                updatedCount++;
            }
        }
        return updatedCount;
    }

    private int saveNew(Long sourceId, List<CollectedJobPosting> newPostings, LocalDateTime seenAt) {
        List<JobPosting> jobPostings = newPostings.stream()
                .map(posting -> new JobPosting(sourceId, posting, seenAt))
                .toList();
        return jobPostingRepository.saveAll(jobPostings).size();
    }
}
