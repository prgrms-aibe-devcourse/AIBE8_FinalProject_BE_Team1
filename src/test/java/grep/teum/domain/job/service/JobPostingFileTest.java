package grep.teum.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.job.dto.CollectedJobPosting;
import grep.teum.domain.job.dto.response.JobFileResponse;
import grep.teum.domain.job.dto.response.JobFolderListResponse;
import grep.teum.domain.job.dto.response.JobFolderResponse;
import grep.teum.domain.job.dto.response.JobPostingFileResponse;
import grep.teum.domain.job.dto.response.JobPostingResponse;
import grep.teum.domain.job.dto.response.JobRegionResponse;
import grep.teum.domain.job.enums.ExperienceLevel;
import grep.teum.domain.job.enums.JobCategory;
import grep.teum.domain.job.enums.JobRegion;
import grep.teum.domain.job.enums.JobStack;
import grep.teum.domain.job.repository.JobPostingRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채용공고 폴더 목록과 파일 내용 조회.
 */
@SpringBootTest
@Transactional
class JobPostingFileTest {

    private static final Long SOURCE_ID = 9001L;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime BASE_DEADLINE =
            LocalDate.now(SEOUL).plusDays(1).atTime(23, 59, 59);

    @Autowired
    private JobPostingService jobPostingService;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 폴더_목록은_개발과_그_외_폴더에_직무_파일을_다섯_개씩_준다() {
        JobFolderListResponse response = jobPostingService.getFolders();

        assertThat(response.folders()).extracting(JobFolderResponse::folderName).containsExactly("dev", "etc");
        assertThat(response.folders().get(0).files())
                .extracting(JobFileResponse::fileName)
                .containsExactly("backend", "frontend", "mobile", "data-ai", "infra-security");
        assertThat(response.folders().get(1).files())
                .extracting(JobFileResponse::name)
                .containsExactly("기획·PM", "디자인", "마케팅", "영업", "경영지원");
    }

    @Test
    void 다른_직무_공고는_들어가지_않는다() {
        save(posting("backend", BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        assertThat(jobPostingService.getPostingFile("FRONTEND").regions()).isEmpty();
    }

    @Test
    void 기술스택은_정해진_순서의_이름으로_주고_없으면_빈_목록을_준다() {
        save(posting("job", BASE_DEADLINE, Set.of(JobRegion.SEOUL)));
        save(new CollectedJobPosting(
                "design",
                "회사 design",
                "디자이너",
                ExperienceLevel.ANY,
                null,
                "https://example.com/design",
                Set.of(JobCategory.DESIGN),
                Set.of(JobRegion.SEOUL),
                Set.of()));

        assertThat(first(jobPostingService.getPostingFile("BACKEND")).stacks()).containsExactly("Java", "Spring");
        JobPostingResponse design = first(jobPostingService.getPostingFile("DESIGN"));
        assertThat(design.stacks()).isEmpty();
        assertThat(design.deadline()).isNull();
    }

    @Test
    void 상시채용끼리는_나중에_저장한_공고가_먼저_온다() {
        save(posting("old", null, Set.of(JobRegion.SEOUL)));
        save(posting("new", null, Set.of(JobRegion.SEOUL)));

        assertThat(companies(jobPostingService.getPostingFile("BACKEND"))).containsExactly("회사 new", "회사 old");
    }

    @Test
    void 마감일이_가까운_순이고_상시채용은_맨_뒤에_온다() {
        save(posting("always", null, Set.of(JobRegion.SEOUL)));
        save(posting("later", BASE_DEADLINE.plusDays(5), Set.of(JobRegion.SEOUL)));
        save(posting("sooner", BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        assertThat(companies(jobPostingService.getPostingFile("BACKEND")))
                .containsExactly("회사 sooner", "회사 later", "회사 always");
    }

    @Test
    void 마감이_지난_공고는_주지_않고_상시채용은_준다() {
        LocalDateTime expired = LocalDateTime.now(SEOUL).minusSeconds(1);
        save(posting("expired", expired, Set.of(JobRegion.SEOUL)));
        save(posting("open", BASE_DEADLINE, Set.of(JobRegion.SEOUL)));
        save(posting("always", null, Set.of(JobRegion.SEOUL)));

        assertThat(companies(jobPostingService.getPostingFile("BACKEND"))).containsExactly("회사 open", "회사 always");
    }

    @Test
    void 마감_시각이_지금과_같은_공고는_아직_준다() {
        save(posting("at-now", BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        assertThat(findIds(BASE_DEADLINE)).hasSize(1);
        assertThat(findIds(BASE_DEADLINE.plusSeconds(1))).isEmpty();
    }

    @Test
    void 공고는_마감일이_가까운_200개만_준다() {
        IntStream.range(0, 201)
                .forEach(i -> save(posting("job-" + i, BASE_DEADLINE.plusDays(i), Set.of(JobRegion.SEOUL))));

        List<String> companies = companies(jobPostingService.getPostingFile("BACKEND"));

        assertThat(companies).hasSize(200).doesNotContain("회사 job-200");
    }

    @Test
    void 근무지가_여러_곳인_공고는_구역마다_들어가고_공고가_없는_지역은_주지_않는다() {
        save(posting("multi", BASE_DEADLINE, Set.of(JobRegion.BUSAN, JobRegion.SEOUL)));
        save(posting("remote", BASE_DEADLINE, Set.of(JobRegion.REMOTE)));

        List<JobRegionResponse> regions =
                jobPostingService.getPostingFile("BACKEND").regions();

        assertThat(regions).extracting(JobRegionResponse::region).containsExactly("서울", "부산", "원격");
        assertThat(regions.get(0).postings())
                .extracting(JobPostingResponse::company)
                .containsExactly("회사 multi");
        assertThat(regions.get(1).postings())
                .extracting(JobPostingResponse::company)
                .containsExactly("회사 multi");
    }

    @Test
    void 공고_응답은_마감일을_날짜로_준다() {
        save(posting("job", BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        JobPostingResponse response = jobPostingService
                .getPostingFile("BACKEND")
                .regions()
                .getFirst()
                .postings()
                .getFirst();

        assertThat(response.deadline()).isEqualTo(BASE_DEADLINE.toLocalDate());
        assertThat(response.link()).isEqualTo("https://example.com/job");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"backend", "CLOUD"})
    void 직무가_비었거나_목록에_없으면_INVALID_JOB_FILTER(String category) {
        assertThatThrownBy(() -> jobPostingService.getPostingFile(category))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_JOB_FILTER);
    }

    private List<Long> findIds(LocalDateTime now) {
        return jobPostingRepository.findIdsByCategory(JobCategory.BACKEND, now, Pageable.unpaged());
    }

    private void save(CollectedJobPosting posting) {
        jobPostingService.createOrUpdatePostings(SOURCE_ID, List.of(posting));
        entityManager.flush();
        entityManager.clear();
    }

    private CollectedJobPosting posting(String externalId, LocalDateTime deadline, Set<JobRegion> regions) {
        return new CollectedJobPosting(
                externalId,
                "회사 " + externalId,
                "백엔드 개발자 " + externalId,
                ExperienceLevel.ANY,
                deadline,
                "https://example.com/" + externalId,
                Set.of(JobCategory.BACKEND),
                regions,
                Set.of(JobStack.SPRING, JobStack.JAVA));
    }

    // 지역 구역을 이어 붙여 공고 순서를 본다. 테스트 공고는 모두 한 지역에만 있다
    private List<String> companies(JobPostingFileResponse response) {
        return response.regions().stream()
                .flatMap(region -> region.postings().stream())
                .map(JobPostingResponse::company)
                .toList();
    }

    private JobPostingResponse first(JobPostingFileResponse response) {
        return response.regions().getFirst().postings().getFirst();
    }
}
