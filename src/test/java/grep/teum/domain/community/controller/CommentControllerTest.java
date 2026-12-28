package grep.teum.domain.community.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.community.entity.Comment;
import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.repository.CommentRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.domain.member.service.MemberService;
import grep.teum.global.security.JwtProvider;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CommentControllerTest {

    private static final String PUBLIC_URL = "/api/public/posts/{postId}/comments";
    private static final String POST_URL = "/api/posts/{postId}/comments";
    private static final String URL = "/api/comments/{commentId}";
    // 다른 글과 섞이지 않게 검색어로 이 테스트의 글만 본다
    private static final String MARK = "댓글테스트표식";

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
    private CommentRepository commentRepository;

    @Autowired
    private EntityManager entityManager;

    private Member writer;
    private Member reader;
    private Post post;

    @BeforeEach
    void setUp() {
        writer = memberRepository.save(Member.createByEmail("comment-writer@test.com", "pw", "댓글쓴이", "COMMAPI001"));
        reader = memberRepository.save(Member.createByEmail("comment-reader@test.com", "pw", "댓글읽음", "COMMAPI002"));
        post = savePost(writer);
    }

    private Post savePost(Member member) {
        return postRepository.saveAndFlush(new Post(member.getId(), MARK, "내용", null));
    }

    private Comment saveComment(Member member, Post target) {
        return commentRepository.saveAndFlush(new Comment(target.getId(), member.getId(), "댓글"));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, Member member) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request.header(
                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(member.getId(), "USER")));
    }

    private ResultActions create(Member member, Long postId, String content) throws Exception {
        return perform(
                post(POST_URL, postId).contentType(MediaType.APPLICATION_JSON).content(body(content)), member);
    }

    private ResultActions update(Member member, Long commentId, String content) throws Exception {
        return perform(
                patch(URL, commentId).contentType(MediaType.APPLICATION_JSON).content(body(content)), member);
    }

    private static String body(String content) {
        return "{\"content\":\"%s\"}".formatted(content);
    }

    @Test
    void 댓글을_쓰면_작성자_닉네임과_함께_돌려준다() throws Exception {
        create(reader, post.getId(), "안녕하세요")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentId").isNumber())
                .andExpect(jsonPath("$.content").value("안녕하세요"))
                .andExpect(jsonPath("$.author.memberId").value(reader.getId()))
                .andExpect(jsonPath("$.author.nickname").value("댓글읽음"))
                .andExpect(jsonPath("$.isMine").value(true));
    }

    @Test
    void 로그인하지_않으면_댓글을_쓸_수_없다() throws Exception {
        mockMvc.perform(post(POST_URL, post.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("댓글")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴한_회원은_토큰이_남아_있어도_댓글을_쓸_수_없다() throws Exception {
        reader.withdraw(LocalDateTime.now());

        create(reader, post.getId(), "댓글").andExpect(status().isNotFound());
    }

    @Test
    void 댓글은_비울_수_없고_500자까지_쓸_수_있다() throws Exception {
        create(reader, post.getId(), " ").andExpect(status().isBadRequest());
        create(reader, post.getId(), "😀".repeat(500)).andExpect(status().isCreated());
        create(reader, post.getId(), "가".repeat(501)).andExpect(status().isBadRequest());
    }

    @Test
    void 욕설이_있으면_쓰지도_고치지도_못한다() throws Exception {
        Comment comment = saveComment(reader, post);

        create(reader, post.getId(), "씨1발")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROFANITY_EXCEPTION"));
        update(reader, comment.getId(), "씨1발")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROFANITY_EXCEPTION"));
    }

    @Test
    void 목록은_오래된_순으로_20개씩_이어서_준다() throws Exception {
        saveComment(reader, savePost(writer));
        List<Integer> ids = IntStream.range(0, 21)
                .mapToObj(i -> saveComment(reader, post).getId().intValue())
                .toList();

        mockMvc.perform(get(PUBLIC_URL, post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.items[*].commentId", contains(ids.subList(0, 20).toArray())))
                .andExpect(jsonPath("$.items[0].isMine").value(false))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.nextCursor").value(String.valueOf(ids.get(19))));
        mockMvc.perform(get(PUBLIC_URL, post.getId()).param("cursor", String.valueOf(ids.get(19))))
                .andExpect(jsonPath("$.items[*].commentId", contains(ids.get(20))))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 없는_글이나_댓글은_404다() throws Exception {
        mockMvc.perform(get(PUBLIC_URL, Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND_EXCEPTION"));
        create(reader, Long.MAX_VALUE, "댓글").andExpect(status().isNotFound());
        update(reader, Long.MAX_VALUE, "댓글")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COMMENT_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 작성자는_댓글을_고치고_지울_수_있다() throws Exception {
        Comment comment = saveComment(reader, post);

        update(reader, comment.getId(), "고친 댓글")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("고친 댓글"));
        perform(delete(URL, comment.getId()), reader).andExpect(status().isNoContent());

        entityManager.flush();
        assertThat(commentRepository.existsById(comment.getId())).isFalse();
    }

    @Test
    void 글쓴이라도_남의_댓글은_고치거나_지울_수_없다() throws Exception {
        Comment comment = saveComment(reader, post);

        update(writer, comment.getId(), "고친 댓글").andExpect(status().isForbidden());
        perform(delete(URL, comment.getId()), writer).andExpect(status().isForbidden());

        assertThat(commentRepository.findById(comment.getId()).orElseThrow().getContent())
                .isEqualTo("댓글");
    }

    @Test
    void 차단한_사이면_서로의_글에_댓글을_쓰지도_보지도_못한다() throws Exception {
        Post readerPost = savePost(reader);
        memberBlockService.createBlock(writer.getId(), reader.getId());

        for (var blocked : List.of(List.of(reader, post), List.of(writer, readerPost))) {
            Member member = (Member) blocked.getFirst();
            Long postId = ((Post) blocked.getLast()).getId();
            create(member, postId, "댓글")
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("POST_NOT_FOUND_EXCEPTION"));
            perform(get(PUBLIC_URL, postId), member).andExpect(status().isNotFound());
        }
    }

    @Test
    void 다른_사람_글에서_차단한_사이의_댓글은_목록과_댓글_수에서_빠진다() throws Exception {
        Member other =
                memberRepository.save(Member.createByEmail("comment-other@test.com", "pw", "다른사람", "COMMAPI003"));
        Post otherPost = savePost(other);
        Comment writerComment = saveComment(writer, otherPost);
        Comment readerComment = saveComment(reader, otherPost);
        memberBlockService.createBlock(writer.getId(), reader.getId());

        expectOnlyMine(writer, otherPost, writerComment);
        expectOnlyMine(reader, otherPost, readerComment);
        mockMvc.perform(get("/api/public/posts/{postId}", otherPost.getId()))
                .andExpect(jsonPath("$.commentCount").value(2));
    }

    private void expectOnlyMine(Member member, Post target, Comment mine) throws Exception {
        perform(get(PUBLIC_URL, target.getId()), member)
                .andExpect(
                        jsonPath("$.items[*].commentId", contains(mine.getId().intValue())));
        perform(get("/api/public/posts/{postId}", target.getId()), member)
                .andExpect(jsonPath("$.commentCount").value(1));
        perform(get("/api/public/posts").param("keyword", MARK), member)
                .andExpect(jsonPath("$.items[0].postId").value(target.getId()))
                .andExpect(jsonPath("$.items[0].commentCount").value(1));
    }

    @Test
    void 글_목록은_글마다_댓글_수를_준다() throws Exception {
        Post withoutComment = savePost(writer);
        saveComment(reader, post);
        saveComment(writer, post);

        mockMvc.perform(get("/api/public/posts").param("keyword", MARK))
                .andExpect(jsonPath("$.items[0].postId").value(withoutComment.getId()))
                .andExpect(jsonPath("$.items[*].commentCount", contains(0, 2)));
    }

    @Test
    void 글을_지우면_댓글도_지워진다() throws Exception {
        Comment comment = saveComment(reader, post);

        perform(delete("/api/posts/{postId}", post.getId()), writer).andExpect(status().isNoContent());

        entityManager.flush();
        assertThat(commentRepository.existsById(comment.getId())).isFalse();
    }

    @Test
    void 탈퇴한_회원의_댓글은_이름을_가리고_2주가_지나면_지운다() throws Exception {
        Comment readerComment = saveComment(reader, post);
        Comment writerComment = saveComment(writer, post);
        reader.withdraw(LocalDateTime.now());

        perform(get(PUBLIC_URL, post.getId()), writer)
                .andExpect(jsonPath("$.items[0].author.memberId").value(nullValue()))
                .andExpect(jsonPath("$.items[0].author.nickname").value("탈퇴한 사용자"));

        Member withdrawn = memberRepository.findById(reader.getId()).orElseThrow();
        ReflectionTestUtils.setField(withdrawn, "deletedAt", LocalDateTime.now().minusDays(15));
        memberService.clearWithdrawnMembers(LocalDateTime.now());
        entityManager.clear();

        assertThat(commentRepository.existsById(readerComment.getId())).isFalse();
        assertThat(commentRepository.existsById(writerComment.getId())).isTrue();
    }
}
