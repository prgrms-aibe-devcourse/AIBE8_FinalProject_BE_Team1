package grep.teum.domain.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import grep.teum.domain.job.dto.CollectedJobPosting;
import grep.teum.domain.job.dto.response.JobCategoryFolderResponse;
import grep.teum.domain.job.dto.response.JobFolderListResponse;
import grep.teum.domain.job.dto.response.JobPostingFileResponse;
import grep.teum.domain.job.dto.response.JobPostingResponse;
import grep.teum.domain.job.dto.response.JobRegionResponse;
import grep.teum.domain.job.enums.ExperienceLevel;
import grep.teum.domain.job.enums.JobCareer;
import grep.teum.domain.job.enums.JobCategory;
import grep.teum.domain.job.enums.JobRegion;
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
import org.junit.jupiter.params.provider.CsvSource;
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

    private static final Long SARAMIN_SOURCE_ID = 9001L;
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
    void 폴더_목록은_직군_4개마다_신입_경력_파일을_준다() {
        JobFolderListResponse response = jobPostingService.getFolders();

        assertThat(response.saramin().folderName()).isEqualTo("saramin");
        assertThat(response.saramin().folders())
                .extracting(JobCategoryFolderResponse::folderName)
                .containsExactly("backend", "frontend", "cloud", "devops");
        assertThat(response.saramin().folders())
                .allSatisfy(folder -> assertThat(folder.files())
                        .extracting(file -> file.career())
                        .containsExactly(JobCareer.NEW, JobCareer.EXPERIENCED));
    }

    @Test
    void 신입_파일에는_신입과_무관_공고가_경력_파일에는_경력과_무관_공고가_들어간다() {
        save(posting("new", ExperienceLevel.NEW, BASE_DEADLINE, Set.of(JobRegion.SEOUL)));
        save(posting("experienced", ExperienceLevel.EXPERIENCED, BASE_DEADLINE, Set.of(JobRegion.SEOUL)));
        save(posting("any", ExperienceLevel.ANY, BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        assertThat(companies(jobPostingService.getPostingFile("BACKEND", "NEW")))
                .containsExactlyInAnyOrder("회사 new", "회사 any");
        assertThat(companies(jobPostingService.getPostingFile("BACKEND", "EXPERIENCED")))
                .containsExactlyInAnyOrder("회사 experienced", "회사 any");
    }

    @Test
    void 다른_직군_공고는_들어가지_않는다() {
        save(new CollectedJobPosting(
                "frontend",
                "회사 frontend",
                "프론트엔드 개발자",
                ExperienceLevel.NEW,
                BASE_DEADLINE,
                "https://www.saramin.co.kr/frontend",
                Set.of(JobCategory.FRONTEND),
                Set.of(JobRegion.SEOUL)));

        assertThat(jobPostingService.getPostingFile("BACKEND", "NEW").regions()).isEmpty();
    }

    @Test
    void 마감일이_가까운_순이고_상시채용은_맨_뒤에_온다() {
        save(posting("always", ExperienceLevel.NEW, null, Set.of(JobRegion.SEOUL)));
        save(posting("later", ExperienceLevel.NEW, BASE_DEADLINE.plusDays(5), Set.of(JobRegion.SEOUL)));
        save(posting("sooner", ExperienceLevel.NEW, BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        assertThat(companies(jobPostingService.getPostingFile("BACKEND", "NEW")))
                .containsExactly("회사 sooner", "회사 later", "회사 always");
    }

    @Test
    void 마감이_지난_공고는_주지_않고_상시채용은_준다() {
        LocalDateTime expired = LocalDateTime.now(SEOUL).minusSeconds(1);
        save(posting("expired", ExperienceLevel.NEW, expired, Set.of(JobRegion.SEOUL)));
        save(posting("open", ExperienceLevel.NEW, BASE_DEADLINE, Set.of(JobRegion.SEOUL)));
        save(posting("always", ExperienceLevel.NEW, null, Set.of(JobRegion.SEOUL)));

        assertThat(companies(jobPostingService.getPostingFile("BACKEND", "NEW")))
                .containsExactly("회사 open", "회사 always");
    }

    @Test
    void 마감_시각이_지금과_같은_공고는_아직_준다() {
        save(posting("at-now", ExperienceLevel.NEW, BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        assertThat(findIds(BASE_DEADLINE)).hasSize(1);
        assertThat(findIds(BASE_DEADLINE.plusSeconds(1))).isEmpty();
    }

    @Test
    void 공고는_마감일이_가까운_200개만_준다() {
        IntStream.range(0, 201)
                .forEach(i -> save(
                        posting("job-" + i, ExperienceLevel.NEW, BASE_DEADLINE.plusDays(i), Set.of(JobRegion.SEOUL))));

        List<String> companies = companies(jobPostingService.getPostingFile("BACKEND", "NEW"));

        assertThat(companies).hasSize(200).doesNotContain("회사 job-200");
    }

    @Test
    void 근무지가_여러_곳인_공고는_구역마다_들어가고_공고가_없는_지역은_주지_않는다() {
        save(posting("multi", ExperienceLevel.NEW, BASE_DEADLINE, Set.of(JobRegion.BUSAN, JobRegion.SEOUL)));
        save(posting("remote", ExperienceLevel.NEW, BASE_DEADLINE, Set.of(JobRegion.REMOTE)));

        List<JobRegionResponse> regions =
                jobPostingService.getPostingFile("BACKEND", "NEW").regions();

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
        save(posting("job", ExperienceLevel.NEW, BASE_DEADLINE, Set.of(JobRegion.SEOUL)));

        JobPostingResponse response = jobPostingService
                .getPostingFile("BACKEND", "NEW")
                .regions()
                .getFirst()
                .postings()
                .getFirst();

        assertThat(response.deadline()).isEqualTo(BASE_DEADLINE.toLocalDate());
        assertThat(response.link()).isEqualTo("https://www.saramin.co.kr/job");
    }

    @ParameterizedTest
    @CsvSource(
            value = {"NULL, NEW", "BACKEND, NULL", "backend, NEW", "AI, NEW", "BACKEND, ANY", "'', NEW"},
            nullValues = "NULL")
    void 직군이나_경력이_비었거나_목록에_없으면_INVALID_JOB_FILTER(String category, String career) {
        assertThatThrownBy(() -> jobPostingService.getPostingFile(category, career))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_JOB_FILTER);
    }

    private List<Long> findIds(LocalDateTime now) {
        return jobPostingRepository.findIdsByCategoryAndExperienceLevels(
                JobCategory.BACKEND, List.of(ExperienceLevel.NEW), now, Pageable.unpaged());
    }

    private void save(CollectedJobPosting posting) {
        jobPostingService.createOrUpdatePostings(SARAMIN_SOURCE_ID, List.of(posting));
        entityManager.flush();
        entityManager.clear();
    }

    private CollectedJobPosting posting(
            String externalId, ExperienceLevel level, LocalDateTime deadline, Set<JobRegion> regions) {
        return new CollectedJobPosting(
                externalId,
                "회사 " + externalId,
                "백엔드 개발자 " + externalId,
                level,
                deadline,
                "https://www.saramin.co.kr/" + externalId,
                Set.of(JobCategory.BACKEND),
                regions);
    }

    // 지역 구역을 이어 붙여 공고 순서를 본다. 테스트 공고는 모두 한 지역에만 있다
    private List<String> companies(JobPostingFileResponse response) {
        return response.regions().stream()
                .flatMap(region -> region.postings().stream())
                .map(JobPostingResponse::company)
                .toList();
    }
}
