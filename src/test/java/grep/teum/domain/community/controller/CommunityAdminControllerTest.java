package grep.teum.domain.community.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.community.entity.Comment;
import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.repository.CommentRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.security.JwtProvider;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CommunityAdminControllerTest {

    private static final String NOTICES_URL = "/api/public/posts/notices";
    private static final String NOTICE_URL = "/api/admin/posts/{postId}/notice";
    private static final String POST_URL = "/api/admin/posts/{postId}";
    private static final String COMMENT_URL = "/api/admin/comments/{commentId}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberBlockService memberBlockService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private EntityManager entityManager;

    private Member writer;
    private Member reader;

    @BeforeEach
    void setUp() {
        writer = memberRepository.save(Member.createByEmail("admin-writer@test.com", "pw", "공지쓴이", "ADMINAPI01"));
        reader = memberRepository.save(Member.createByEmail("admin-reader@test.com", "pw", "공지읽는이", "ADMINAPI02"));
    }

    private Post savePost(String title) {
        return postRepository.saveAndFlush(new Post(writer.getId(), title, "내용", null));
    }

    private ResultActions performAs(String role, MockHttpServletRequestBuilder request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        ResultActions result = mockMvc.perform(request.header(
                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(reader.getId(), role)));
        entityManager.flush();
        entityManager.clear();
        return result;
    }

    @Test
    void 공지는_하나만_남고_고정해도_수정_시각은_그대로다() throws Exception {
        Post first = savePost("첫 공지");
        Post second = savePost("새 공지");
        LocalDateTime updatedAt =
                postRepository.findById(second.getId()).orElseThrow().getUpdatedAt();

        performAs("ADMIN", put(NOTICE_URL, first.getId())).andExpect(status().isNoContent());
        performAs("ADMIN", put(NOTICE_URL, second.getId())).andExpect(status().isNoContent());

        mockMvc.perform(get(NOTICES_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].postId").value(second.getId()))
                .andExpect(jsonPath("$[0].isNotice").value(true));
        assertThat(postRepository.findById(first.getId()).orElseThrow().isNotice())
                .isFalse();
        assertThat(postRepository.findById(second.getId()).orElseThrow().getUpdatedAt())
                .isEqualToIgnoringNanos(updatedAt);
    }

    @Test
    void 공지를_풀면_일반_글로_남는다() throws Exception {
        Post post = savePost("공지");
        performAs("ADMIN", put(NOTICE_URL, post.getId())).andExpect(status().isNoContent());

        performAs("ADMIN", delete(NOTICE_URL, post.getId())).andExpect(status().isNoContent());

        mockMvc.perform(get(NOTICES_URL)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        assertThat(postRepository.existsById(post.getId())).isTrue();
    }

    @Test
    void 공지는_차단한_사이여도_보인다() throws Exception {
        Post notice = savePost("공지");
        Post other = savePost("일반 글");
        performAs("ADMIN", put(NOTICE_URL, notice.getId())).andExpect(status().isNoContent());
        memberBlockService.createBlock(reader.getId(), writer.getId());

        performAs("USER", get(NOTICES_URL)).andExpect(jsonPath("$", hasSize(1)));
        performAs("USER", get("/api/public/posts/{postId}", notice.getId())).andExpect(status().isOk());
        performAs("USER", get("/api/public/posts/{postId}", other.getId())).andExpect(status().isNotFound());
    }

    @Test
    void 관리자는_다른_회원의_글과_댓글을_지운다() throws Exception {
        Post post = savePost("규칙을 어긴 글");
        Post commented = savePost("댓글이 달린 글");
        Comment comment = commentRepository.saveAndFlush(new Comment(commented.getId(), writer.getId(), "규칙을 어긴 댓글"));

        performAs("ADMIN", delete(POST_URL, post.getId())).andExpect(status().isNoContent());
        performAs("ADMIN", delete(COMMENT_URL, comment.getId())).andExpect(status().isNoContent());

        assertThat(postRepository.existsById(post.getId())).isFalse();
        assertThat(commentRepository.existsById(comment.getId())).isFalse();
        assertThat(postRepository.existsById(commented.getId())).isTrue();
    }

    @Test
    void 관리자가_아니면_모두_403이고_아무것도_바뀌지_않는다() throws Exception {
        Post post = savePost("글");
        Comment comment = commentRepository.saveAndFlush(new Comment(post.getId(), writer.getId(), "댓글"));

        performAs("USER", put(NOTICE_URL, post.getId())).andExpect(status().isForbidden());
        performAs("USER", delete(NOTICE_URL, post.getId())).andExpect(status().isForbidden());
        performAs("USER", delete(POST_URL, post.getId())).andExpect(status().isForbidden());
        performAs("USER", delete(COMMENT_URL, comment.getId())).andExpect(status().isForbidden());

        assertThat(postRepository.findById(post.getId()).orElseThrow().isNotice())
                .isFalse();
        assertThat(commentRepository.existsById(comment.getId())).isTrue();
    }

    @Test
    void 없는_글과_댓글은_404다() throws Exception {
        performAs("ADMIN", put(NOTICE_URL, Long.MAX_VALUE)).andExpect(status().isNotFound());
        performAs("ADMIN", delete(NOTICE_URL, Long.MAX_VALUE)).andExpect(status().isNotFound());
        performAs("ADMIN", delete(POST_URL, Long.MAX_VALUE)).andExpect(status().isNotFound());
        performAs("ADMIN", delete(COMMENT_URL, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }
}
