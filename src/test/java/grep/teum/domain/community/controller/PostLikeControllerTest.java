package grep.teum.domain.community.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.entity.PostLike;
import grep.teum.domain.community.repository.PostLikeRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.security.JwtProvider;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PostLikeControllerTest {

    private static final String URL = "/api/posts/{postId}/likes";
    private static final String POST_URL = "/api/public/posts/{postId}";
    // 다른 글과 섞이지 않게 검색어로 이 테스트의 글만 본다
    private static final String MARK = "좋아요테스트표식";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberBlockService memberBlockService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PostLikeRepository postLikeRepository;

    @Autowired
    private EntityManager entityManager;

    private Member writer;
    private Member reader;
    private Post post;

    @BeforeEach
    void setUp() {
        writer = memberRepository.save(Member.createByEmail("like-writer@test.com", "pw", "좋아요쓴이", "LIKEAPI001"));
        reader = memberRepository.save(Member.createByEmail("like-reader@test.com", "pw", "좋아요읽음", "LIKEAPI002"));
        post = savePost();
    }

    private Post savePost() {
        return postRepository.saveAndFlush(new Post(writer.getId(), MARK, "내용", null));
    }

    private void saveLike(Member member) {
        postLikeRepository.saveAndFlush(new PostLike(post.getId(), member.getId()));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, Member member) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request.header(
                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(member.getId(), "USER")));
    }

    private void expectLike(ResultActions result, int likeCount, boolean isLiked) throws Exception {
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.likeCount").value(likeCount))
                .andExpect(jsonPath("$.isLiked").value(isLiked));
    }

    @Test
    void 여러_번_누르고_취소해도_한_번만_센다() throws Exception {
        saveLike(writer);

        expectLike(perform(post(URL, post.getId()), reader), 2, true);
        expectLike(perform(post(URL, post.getId()), reader), 2, true);
        expectLike(perform(delete(URL, post.getId()), reader), 1, false);
        expectLike(perform(delete(URL, post.getId()), reader), 1, false);
    }

    @Test
    void 로그인하지_않으면_누르거나_취소할_수_없다() throws Exception {
        mockMvc.perform(post(URL, post.getId())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(URL, post.getId())).andExpect(status().isUnauthorized());
    }

    @Test
    void 없는_글이나_차단한_사이인_회원의_글이면_404를_준다() throws Exception {
        expectPostNotFound(Long.MAX_VALUE);
        memberBlockService.createBlock(writer.getId(), reader.getId());
        expectPostNotFound(post.getId());
    }

    private void expectPostNotFound(Long postId) throws Exception {
        perform(post(URL, postId), reader)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND_EXCEPTION"));
        perform(delete(URL, postId), reader)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 탈퇴한_회원은_누를_수_없다() throws Exception {
        reader.withdraw(LocalDateTime.now());

        perform(post(URL, post.getId()), reader).andExpect(status().isNotFound());
    }

    @Test
    void 글_상세는_좋아요_수와_내가_눌렀는지를_준다() throws Exception {
        saveLike(reader);

        expectLike(perform(get(POST_URL, post.getId()), reader), 1, true);
        expectLike(perform(get(POST_URL, post.getId()), writer), 1, false);
        expectLike(mockMvc.perform(get(POST_URL, post.getId())), 1, false);
    }

    @Test
    void 글_목록은_글마다_좋아요_수를_준다() throws Exception {
        savePost();
        saveLike(reader);
        saveLike(writer);

        mockMvc.perform(get("/api/public/posts").param("keyword", MARK))
                .andExpect(jsonPath("$.items[*].likeCount", contains(0, 2)));
    }

    @Test
    void 글을_지우면_좋아요도_지워진다() throws Exception {
        saveLike(reader);

        perform(delete("/api/posts/{postId}", post.getId()), writer).andExpect(status().isNoContent());

        entityManager.flush();
        assertThat(postLikeRepository.countByPostId(post.getId())).isZero();
    }

    @Test
    void 탈퇴하고_2주가_지나면_그_회원의_좋아요만_지운다() {
        saveLike(reader);
        saveLike(writer);
        reader.withdraw(LocalDateTime.now());
        ReflectionTestUtils.setField(reader, "deletedAt", LocalDateTime.now().minusDays(15));
        entityManager.flush();

        memberService.clearWithdrawnMembers(LocalDateTime.now());

        assertThat(postLikeRepository.existsByPostIdAndMemberId(post.getId(), reader.getId()))
                .isFalse();
        assertThat(postLikeRepository.existsByPostIdAndMemberId(post.getId(), writer.getId()))
                .isTrue();
    }
}
