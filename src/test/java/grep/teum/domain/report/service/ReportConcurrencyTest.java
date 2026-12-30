package grep.teum.domain.report.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.domain.report.dto.request.ReportRequest;
import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.enums.ReportTargetType;
import grep.teum.domain.report.repository.ReportRepository;
import grep.teum.domain.report.repository.SanctionRepository;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

// 여러 트랜잭션이 겹쳐야 해서 @Transactional을 붙이지 않고 직접 지운다
@SpringBootTest
class ReportConcurrencyTest {

    private static final int REPORTER_COUNT = 3;
    private static final int ADMIN_COUNT = 5;

    @Autowired
    private ReportService reportService;

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private SanctionRepository sanctionRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long writerId;
    private List<Long> reporterIds;
    private Long postId;

    @BeforeEach
    void setUp() {
        writerId = memberRepository
                .save(Member.createByEmail("report-concurrent@test.com", "pw", "동시신고", "REPORTCON1"))
                .getId();
        reporterIds = IntStream.range(0, REPORTER_COUNT)
                .mapToObj(i -> memberRepository
                        .save(Member.createByEmail(
                                "report-concurrent" + i + "@test.com", "pw", "동시신고" + i, "REPORTCO0" + i))
                        .getId())
                .toList();
        postId = postRepository.save(new Post(writerId, "제목", "내용", null)).getId();
    }

    @AfterEach
    void tearDown() {
        sanctionRepository.deleteAll(sanctionRepository.findAll().stream()
                .filter(sanction -> sanction.getMemberId().equals(writerId))
                .toList());
        reportRepository.deleteAll(reportRepository.findAll().stream()
                .filter(report -> report.getReportedMemberId().equals(writerId))
                .toList());
        postRepository.deleteById(postId);
        memberRepository.deleteAllById(reporterIds);
        memberRepository.deleteById(writerId);
    }

    @Test
    void 세_명이_동시에_신고해도_가려지고_여러_관리자가_동시에_승인해도_한_번만_제재한다() throws Exception {
        List<Future<Boolean>> reported = runTogether(reporterIds.stream()
                .<Callable<Boolean>>map(reporterId -> () -> {
                    reportService.createReport(reporterId, toRequest());
                    return true;
                })
                .toList());
        assertThat(reported).allMatch(result -> result.state() == Future.State.SUCCESS);
        assertThat(postRepository.findById(postId).orElseThrow().isHidden()).isTrue();

        Long reportId = reportRepository.findAll().stream()
                .filter(report -> report.getReportedMemberId().equals(writerId))
                .findFirst()
                .orElseThrow()
                .getId();
        List<Future<Boolean>> handled = runTogether(IntStream.range(0, ADMIN_COUNT)
                .<Callable<Boolean>>mapToObj(i -> () -> {
                    reportService.handleReport(reportId, true);
                    return true;
                })
                .toList());
        assertThat(handled)
                .filteredOn(result -> result.state() == Future.State.SUCCESS)
                .hasSize(1);
        assertThat(sanctionRepository.countByMemberId(writerId)).isEqualTo(1);
    }

    private ReportRequest toRequest() {
        ReportRequest request = new ReportRequest();
        ReflectionTestUtils.setField(request, "targetType", ReportTargetType.POST);
        ReflectionTestUtils.setField(request, "targetId", postId);
        ReflectionTestUtils.setField(request, "reason", ReportReason.ABUSE);
        return request;
    }

    private List<Future<Boolean>> runTogether(List<Callable<Boolean>> requests) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
            return executor.invokeAll(requests);
        }
    }
}
