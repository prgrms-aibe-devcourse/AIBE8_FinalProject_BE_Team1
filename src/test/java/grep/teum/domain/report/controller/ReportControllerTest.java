package grep.teum.domain.report.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.community.entity.Comment;
import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.repository.CommentRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.member.dto.MembersClearedEvent;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.domain.report.entity.Report;
import grep.teum.domain.report.enums.ReportReason;
import grep.teum.domain.report.repository.ReportRepository;
import grep.teum.domain.report.repository.SanctionRepository;
import grep.teum.domain.report.service.SanctionService;
import grep.teum.global.security.JwtProvider;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportControllerTest {

    private static final String REPORTS_URL = "/api/reports";
    private static final String ADMIN_REPORTS_URL = "/api/admin/reports";
    private static final String MY_SANCTION_URL = "/api/sanctions/me";
    private static final String POST_BODY = "{\"title\":\"새 글\",\"content\":\"내용\"}";
    private static final String COMMENT_BODY = "{\"content\":\"새 댓글\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private SanctionRepository sanctionRepository;

    @Autowired
    private SanctionService sanctionService;

    @Autowired
    private ApplicationEventPublisher applicationEventPublisher;

    @Autowired
    private EntityManager entityManager;

    private Member writer;
    private final List<Member> reporters = new ArrayList<>();

    @BeforeEach
    void setUp() {
        writer = memberRepository.save(Member.createByEmail("report-writer@test.com", "pw", "신고당한이", "REPORTW001"));
        for (int i = 0; i < 3; i++) {
            reporters.add(memberRepository.save(
                    Member.createByEmail("reporter" + i + "@test.com", "pw", "신고한이" + i, "REPORTR00" + i)));
        }
    }

    private Post savePost(String title) {
        return postRepository.saveAndFlush(new Post(writer.getId(), title, "신고할 내용", null));
    }

    private ResultActions perform(Member member, String role, MockHttpServletRequestBuilder request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        ResultActions result = mockMvc.perform(request.header(
                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(member.getId(), role)));
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    private ResultActions report(Member member, String targetType, Long targetId, String reason) throws Exception {
        String body =
                "{\"targetType\":\"%s\",\"targetId\":%d,\"reason\":\"%s\"}".formatted(targetType, targetId, reason);
        return perform(
                member,
                "USER",
                post(REPORTS_URL).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions handle(Long reportId, boolean accepted) throws Exception {
        return perform(
                reporters.getFirst(),
                "ADMIN",
                patch(ADMIN_REPORTS_URL + "/{reportId}", reportId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":" + accepted + "}"));
    }

    private void reportAndAccept(String title) throws Exception {
        report(reporters.getFirst(), "POST", savePost(title).getId(), "ABUSE");
        handle(reportRepository.findAll().getLast().getId(), true).andExpect(status().isNoContent());
    }

    private ResultActions writePost() throws Exception {
        return perform(
                writer,
                "USER",
                post("/api/posts").contentType(MediaType.APPLICATION_JSON).content(POST_BODY));
    }

    @Test
    void 세_명이_신고하면_작성자에게도_가려지고_한_번_더_신고할_수_없다() throws Exception {
        Post target = savePost("가려질 글");
        report(reporters.get(0), "POST", target.getId(), "ABUSE").andExpect(status().isCreated());
        report(reporters.get(0), "POST", target.getId(), "SPAM")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_REPORTED_EXCEPTION"));
        report(reporters.get(1), "POST", target.getId(), "SPAM").andExpect(status().isCreated());
        perform(writer, "USER", get("/api/public/posts/{postId}", target.getId()))
                .andExpect(status().isOk());

        report(reporters.get(2), "POST", target.getId(), "ABUSE").andExpect(status().isCreated());

        perform(writer, "USER", get("/api/public/posts/{postId}", target.getId()))
                .andExpect(status().isNotFound());
        perform(writer, "USER", get("/api/public/posts").param("keyword", "가려질 글"))
                .andExpect(jsonPath("$.items", hasSize(0)));
        perform(
                        writer,
                        "USER",
                        patch("/api/posts/{postId}", target.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(POST_BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void 댓글도_세_명이_신고하면_목록과_댓글_수에서_빠진다() throws Exception {
        Post target = savePost("댓글이 달린 글");
        Comment comment = commentRepository.saveAndFlush(new Comment(target.getId(), writer.getId(), "나쁜 댓글"));
        for (Member reporter : reporters) {
            report(reporter, "COMMENT", comment.getId(), "ABUSE").andExpect(status().isCreated());
        }

        perform(writer, "USER", get("/api/public/posts/{postId}/comments", target.getId()))
                .andExpect(jsonPath("$.items", hasSize(0)));
        perform(writer, "USER", get("/api/public/posts").param("keyword", "댓글이 달린 글"))
                .andExpect(jsonPath("$.items[0].commentCount").value(0));
    }

    @Test
    void 내가_쓴_것과_공지와_없는_글은_신고할_수_없다() throws Exception {
        Post target = savePost("공지가 될 글");
        Comment comment = commentRepository.saveAndFlush(new Comment(target.getId(), writer.getId(), "내 댓글"));
        report(writer, "POST", target.getId(), "ABUSE").andExpect(status().isBadRequest());
        report(writer, "COMMENT", comment.getId(), "ABUSE").andExpect(status().isBadRequest());

        postRepository.changeNotice(target.getId());
        report(reporters.getFirst(), "POST", target.getId(), "ABUSE")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REPORT_NOT_ALLOWED_EXCEPTION"));

        report(reporters.getFirst(), "POST", Long.MAX_VALUE, "ABUSE").andExpect(status().isNotFound());
        report(reporters.getFirst(), "COMMENT", Long.MAX_VALUE, "ABUSE").andExpect(status().isNotFound());
        report(reporters.getFirst(), "POST", target.getId(), "UNKNOWN").andExpect(status().isBadRequest());
    }

    @Test
    void 관리자는_같은_글의_신고를_하나로_보고_글을_고치거나_지워도_신고한_내용을_본다() throws Exception {
        Post target = savePost("처음 제목");
        report(reporters.get(0), "POST", target.getId(), "ABUSE");
        perform(
                writer,
                "USER",
                patch("/api/posts/{postId}", target.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(POST_BODY));
        report(reporters.get(1), "POST", target.getId(), "SPAM");
        postRepository.deleteById(target.getId());

        perform(reporters.getFirst(), "ADMIN", get(ADMIN_REPORTS_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].title").value("처음 제목"))
                .andExpect(jsonPath("$.items[0].content").value("신고할 내용"))
                .andExpect(jsonPath("$.items[0].author.nickname").value("신고당한이"))
                .andExpect(jsonPath("$.items[0].reportCount").value(2))
                .andExpect(jsonPath("$.items[0].reasons", containsInAnyOrder("ABUSE", "SPAM")))
                .andExpect(jsonPath("$.items[0].nextSanction").value("WARNING"));
        // 지운 글의 신고도 승인할 수 있다
        handle(reportRepository.findAll().getFirst().getId(), true).andExpect(status().isNoContent());
        assertThat(sanctionRepository.countByMemberId(writer.getId())).isEqualTo(1);
    }

    @Test
    void 관리자가_아니면_신고_목록과_처리를_쓸_수_없다() throws Exception {
        perform(writer, "USER", get(ADMIN_REPORTS_URL)).andExpect(status().isForbidden());
        perform(writer, "USER", get(ADMIN_REPORTS_URL + "/1/messages")).andExpect(status().isForbidden());
        perform(
                        writer,
                        "USER",
                        patch(ADMIN_REPORTS_URL + "/1")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"accepted\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void 기각하면_다시_보이고_제재가_없고_또_처리할_수_없다() throws Exception {
        Post target = savePost("억울한 글");
        for (Member reporter : reporters) {
            report(reporter, "POST", target.getId(), "ABUSE");
        }
        Long reportId = reportRepository.findAll().getLast().getId();

        handle(reportId, false).andExpect(status().isNoContent());

        perform(writer, "USER", get("/api/public/posts/{postId}", target.getId()))
                .andExpect(status().isOk());
        perform(writer, "USER", get(MY_SANCTION_URL))
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.type", nullValue()));
        perform(reporters.getFirst(), "ADMIN", get(ADMIN_REPORTS_URL)).andExpect(jsonPath("$.items", hasSize(0)));
        // 늦게 누른 관리자의 승인이 이미 다시 보이게 한 글을 가리지 않는다
        assertThat(postRepository.findById(target.getId()).orElseThrow().isHidden())
                .isFalse();
    }

    @Test
    void 이미_처리한_신고와_없는_신고는_처리할_수_없다() throws Exception {
        Post target = savePost("한 번만 처리할 글");
        report(reporters.getFirst(), "POST", target.getId(), "ABUSE");
        Long reportId = reportRepository.findAll().getLast().getId();
        handle(reportId, true).andExpect(status().isNoContent());

        handle(reportId, true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REPORT_ALREADY_HANDLED_EXCEPTION"));
        handle(Long.MAX_VALUE, true).andExpect(status().isNotFound());
        assertThat(sanctionRepository.countByMemberId(writer.getId())).isEqualTo(1);
    }

    @Test
    void 승인할_때마다_경고_3일_7일_순서로_제재하고_정지_중에는_쓸_수_없다() throws Exception {
        Post existing = savePost("원래 있던 글");
        reportAndAccept("첫 번째");
        perform(writer, "USER", get(MY_SANCTION_URL))
                .andExpect(jsonPath("$.type").value("WARNING"))
                .andExpect(jsonPath("$.suspendedUntil", nullValue()));
        writePost().andExpect(status().isCreated());

        reportAndAccept("두 번째");
        perform(writer, "USER", get(MY_SANCTION_URL))
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.type").value("THREE_DAYS"))
                .andExpect(jsonPath("$.suspendedUntil", notNullValue()));
        writePost()
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("WRITING_SUSPENDED_EXCEPTION"))
                .andExpect(jsonPath("$.errors.suspendedUntil", notNullValue()));
        perform(
                        writer,
                        "USER",
                        patch("/api/posts/{postId}", existing.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(POST_BODY))
                .andExpect(status().isForbidden());
        perform(
                        writer,
                        "USER",
                        post("/api/posts/{postId}/comments", existing.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(COMMENT_BODY))
                .andExpect(status().isForbidden());

        reportAndAccept("세 번째");
        reportAndAccept("네 번째");
        perform(writer, "USER", get(MY_SANCTION_URL))
                .andExpect(jsonPath("$.count").value(4))
                .andExpect(jsonPath("$.type").value("SEVEN_DAYS"));
    }

    @Test
    void 탈퇴_정리_때_신고당한_내용과_제재를_지운다() throws Exception {
        reportAndAccept("지워질 신고");

        applicationEventPublisher.publishEvent(new MembersClearedEvent(List.of(writer.getId())));

        assertThat(reportRepository.findAll())
                .extracting(Report::getReportedMemberId)
                .doesNotContain(writer.getId());
        assertThat(sanctionService.getMySanction(writer.getId()).count()).isZero();
    }

    @Test
    void 글과_댓글의_번호가_같아도_신고를_섞지_않는다() {
        Post target = savePost("글");
        Comment comment = commentRepository.saveAndFlush(new Comment(target.getId(), writer.getId(), "댓글"));

        Report postReport = Report.ofPost(1L, target, ReportReason.ABUSE);
        Report commentReport = Report.ofComment(1L, comment, ReportReason.ABUSE);

        assertThat(postReport.isSameTarget(commentReport)).isFalse();
        assertThat(postReport.isSameTarget(Report.ofPost(2L, target, ReportReason.SPAM)))
                .isTrue();
    }
}
