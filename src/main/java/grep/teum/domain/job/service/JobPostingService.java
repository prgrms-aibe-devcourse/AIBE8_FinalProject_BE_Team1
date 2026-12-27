package grep.teum.domain.job.service;

import grep.teum.domain.job.dto.CollectedJobPosting;
import grep.teum.domain.job.dto.JobPostingSaveResult;
import grep.teum.domain.job.dto.response.JobFileResponse;
import grep.teum.domain.job.dto.response.JobFolderListResponse;
import grep.teum.domain.job.dto.response.JobFolderResponse;
import grep.teum.domain.job.dto.response.JobPostingFileResponse;
import grep.teum.domain.job.dto.response.JobPostingResponse;
import grep.teum.domain.job.dto.response.JobRegionResponse;
import grep.teum.domain.job.entity.JobPosting;
import grep.teum.domain.job.enums.JobCategory;
import grep.teum.domain.job.enums.JobGroup;
import grep.teum.domain.job.enums.JobRegion;
import grep.teum.domain.job.enums.JobStack;
import grep.teum.domain.job.mapper.JobPostingMapper;
import grep.teum.domain.job.repository.JobPostingRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JobPostingService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int MAX_POSTING_COUNT = 200;

    private final JobPostingRepository jobPostingRepository;
    private final JobPostingMapper jobPostingMapper;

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

    /**
     * 마감 시각이 cutoff보다 이른 공고를 직무·지역·기술스택과 함께 지우고, 지운 공고 수를 돌려준다. (채용공고 정책 POL-JOB-14)
     */
    @Transactional
    public int deleteExpiredPostings(LocalDateTime cutoff) {
        jobPostingRepository.deleteCategoriesByDeadlineBefore(cutoff);
        jobPostingRepository.deleteRegionsByDeadlineBefore(cutoff);
        jobPostingRepository.deleteStacksByDeadlineBefore(cutoff);
        return jobPostingRepository.deleteAllByDeadlineBefore(cutoff);
    }

    /**
     * 이번 목록에 없는 공고를 지우고, 지운 공고 수를 돌려준다. 마감일이 없는 출처는 이렇게만 내려간 공고를 알 수 있다.
     * 목록을 받지 못한 회사(missedCompanies)의 공고는 남긴다. 받은 공고가 하나도 없으면 지우지 않는다.
     */
    @Transactional
    public int deleteMissingPostings(Long sourceId, List<String> externalIds, Set<String> missedCompanies) {
        if (externalIds.isEmpty()) {
            return 0;
        }
        List<JobPosting> missing = jobPostingRepository.findAllMissing(sourceId, externalIds).stream()
                .filter(posting -> !missedCompanies.contains(posting.getCompanyName()))
                .toList();
        jobPostingRepository.deleteAll(missing);
        return missing.size();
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

    /**
     * 채용공고 폴더 목록. 탐색기는 파일 이름만 보여 주므로 DB를 조회하지 않고 enum으로 만든다.
     * 공고가 0건인 직무도 파일이 보여야 하므로 enum의 values()를 기준으로 돈다. (채용공고 정책 POL-JOB-09)
     */
    public JobFolderListResponse getFolders() {
        List<JobFolderResponse> folders = Arrays.stream(JobGroup.values())
                .map(group -> new JobFolderResponse(group.getFolderName(), getFiles(group)))
                .toList();
        return new JobFolderListResponse(folders);
    }

    private List<JobFileResponse> getFiles(JobGroup group) {
        return Arrays.stream(JobCategory.values())
                .filter(category -> category.getGroup() == group)
                .map(category -> new JobFileResponse(category, category.getLabel(), category.getFileName()))
                .toList();
    }

    /**
     * 화면의 기술스택 필터에 보여 줄 이름 목록.
     */
    public List<String> getStacks() {
        return Arrays.stream(JobStack.values()).map(JobStack::getLabel).toList();
    }

    /**
     * 채용공고 파일 내용. 마감이 지나지 않은 공고를 마감일이 가까운 순으로 200개를 고르고 상시채용은 맨 뒤에 둔다. (채용공고 정책 POL-JOB-15)
     * 고른 공고를 지역 구역으로 묶는다. 근무지가 여러 곳인 공고는 구역마다 들어가고, 공고가 없는 지역은 주지 않는다.
     */
    public JobPostingFileResponse getPostingFile(String categoryValue) {
        JobCategory category = parseCategory(categoryValue);

        List<Long> ids = jobPostingRepository.findIdsByCategory(
                category, LocalDateTime.now(SEOUL), PageRequest.of(0, MAX_POSTING_COUNT));
        return new JobPostingFileResponse(category, groupByRegion(findInIdOrder(ids)));
    }

    // enum으로 바로 받으면 공통 INVALID_TYPE_EXCEPTION이 나가므로 문자열로 받아 명세의 INVALID_JOB_FILTER로 바꾼다
    private JobCategory parseCategory(String value) {
        return Arrays.stream(JobCategory.values())
                .filter(candidate -> candidate.name().equals(value))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_JOB_FILTER));
    }

    // in 조회는 순서를 지키지 않으므로 id 목록의 순서(마감일 순)로 다시 놓는다
    private List<JobPosting> findInIdOrder(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, JobPosting> postingsById = jobPostingRepository.findAllWithRegionsAndStacksByIdIn(ids).stream()
                .collect(Collectors.toMap(JobPosting::getId, Function.identity()));
        return ids.stream().map(postingsById::get).toList();
    }

    // EnumMap은 enum 선언 순서로 돌므로 지역 순서가 정책 순서(서울 → 기타)와 같다
    private List<JobRegionResponse> groupByRegion(List<JobPosting> postings) {
        Map<JobRegion, List<JobPostingResponse>> postingsByRegion = new EnumMap<>(JobRegion.class);
        for (JobPosting posting : postings) {
            JobPostingResponse response = jobPostingMapper.toResponse(posting);
            posting.getRegionValues()
                    .forEach(region -> postingsByRegion
                            .computeIfAbsent(region, ignored -> new ArrayList<>())
                            .add(response));
        }
        return postingsByRegion.entrySet().stream()
                .map(entry -> new JobRegionResponse(entry.getKey().getLabel(), entry.getValue()))
                .toList();
    }
}
