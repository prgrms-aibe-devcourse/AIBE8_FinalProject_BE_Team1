package grep.teum.domain.community.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.block.service.MemberBlockService;
import grep.teum.domain.community.entity.Post;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class PostControllerTest {

    private static final String PUBLIC_URL = "/api/public/posts";
    private static final String URL = "/api/posts";
    // 다른 글과 섞이지 않게 검색어로 이 테스트의 글만 본다
    private static final String MARK = "글테스트표식";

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
    private EntityManager entityManager;

    private Member writer;
    private Member reader;

    @BeforeEach
    void setUp() {
        writer = memberRepository.save(Member.createByEmail("post-writer@test.com", "pw", "글쓴사람", "POSTAPI001"));
        reader = memberRepository.save(Member.createByEmail("post-reader@test.com", "pw", "글읽는이", "POSTAPI002"));
    }

    private Post savePost(Member member, String title, String content) {
        return postRepository.saveAndFlush(new Post(member.getId(), title, content, null));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, Member member) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request.header(
                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(member.getId(), "USER")));
    }

    private ResultActions create(String body) throws Exception {
        return perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body), writer);
    }

    private ResultActions update(Member member, Long postId, String body) throws Exception {
        return perform(
                patch(URL + "/{postId}", postId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body),
                member);
    }

    private static String body(String title, String content) {
        return "{\"title\":\"%s\",\"content\":\"%s\"}".formatted(title, content);
    }

    @Test
    void 글을_쓰면_작성자_닉네임과_함께_돌려준다() throws Exception {
        create("""
                        {"title":"제목","content":"내용","sourceUrl":"https://example.com/a"}
                        """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.postId").isNumber())
                .andExpect(jsonPath("$.author.memberId").value(writer.getId()))
                .andExpect(jsonPath("$.author.nickname").value("글쓴사람"))
                .andExpect(jsonPath("$.sourceUrl").value("https://example.com/a"))
                .andExpect(jsonPath("$.isMine").value(true));
    }

    @Test
    void 로그인하지_않으면_글을_쓸_수_없다() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body("제목", "내용")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 탈퇴한_회원은_토큰이_남아_있어도_글을_쓸_수_없다() throws Exception {
        writer.withdraw(LocalDateTime.now());

        create(body("제목", "내용")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"title\":\" \",\"content\":\"내용\"}",
                "{\"title\":\"제목\"}",
                "{\"title\":\"제목\",\"content\":\"내용\",\"sourceUrl\":\"javascript:alert(1)\"}"
            })
    void 잘못된_입력은_400이다(String body) throws Exception {
        create(body).andExpect(status().isBadRequest());
    }

    @Test
    void 제목은_100자_내용은_5000자까지_쓸_수_있다() throws Exception {
        create(body("가".repeat(100), "😀".repeat(5000))).andExpect(status().isCreated());
        create(body("가".repeat(101), "내용")).andExpect(status().isBadRequest());
        create(body("제목", "가".repeat(5001))).andExpect(status().isBadRequest());
    }

    @Test
    void 제목이나_내용에_욕설이_있으면_쓰지도_고치지도_못한다() throws Exception {
        Post post = savePost(writer, "제목", "내용");

        for (String body : List.of(body("씨1발", "내용"), body("제목", "병신아"))) {
            create(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("PROFANITY_EXCEPTION"));
            update(writer, post.getId(), body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("PROFANITY_EXCEPTION"));
        }
    }

    @Test
    void 목록은_최신순으로_20개씩_이어서_준다() throws Exception {
        List<Integer> ids = IntStream.range(0, 21)
                .mapToObj(i -> savePost(writer, MARK + i, "내용").getId().intValue())
                .toList()
                .reversed();

        mockMvc.perform(get(PUBLIC_URL).param("keyword", MARK))
                .andExpect(status().isOk())
                .andExpect(jsonPath(
                        "$.items[*].postId", contains(ids.subList(0, 20).toArray())))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.nextCursor").value(String.valueOf(ids.get(19))));
        mockMvc.perform(get(PUBLIC_URL).param("keyword", MARK).param("cursor", String.valueOf(ids.get(19))))
                .andExpect(jsonPath("$.items[*].postId", contains(ids.get(20))))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void 검색어가_없으면_전체_글을_준다() throws Exception {
        Post post = savePost(writer, "제목", "내용");

        mockMvc.perform(get(PUBLIC_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].postId").value(post.getId()));
    }

    @Test
    void 제목과_내용에서_대소문자_없이_글자_그대로_찾는다() throws Exception {
        Post inTitle = savePost(writer, MARK + " Spring 100%", "내용");
        Post inContent = savePost(writer, "제목", MARK + " spring 100% 활용");
        savePost(writer, MARK + " spring 1000", "내용");

        mockMvc.perform(get(PUBLIC_URL).param("keyword", " " + MARK + " SPRING 100% "))
                .andExpect(jsonPath(
                        "$.items[*].postId",
                        contains(inContent.getId().intValue(), inTitle.getId().intValue())));
    }

    @Test
    void 상세를_볼_때마다_조회수가_오르고_수정_시각은_그대로다() throws Exception {
        Post post = savePost(writer, "제목", "내용");
        LocalDateTime updatedAt =
                postRepository.findById(post.getId()).orElseThrow().getUpdatedAt();

        mockMvc.perform(get(PUBLIC_URL + "/{postId}", post.getId()));
        entityManager.clear();
        perform(get(PUBLIC_URL + "/{postId}", post.getId()), reader)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewCount").value(2))
                .andExpect(jsonPath("$.content").value("내용"))
                .andExpect(jsonPath("$.isMine").value(false));

        assertThat(postRepository.findById(post.getId()).orElseThrow().getUpdatedAt())
                .isEqualToIgnoringNanos(updatedAt);
    }

    @Test
    void 없는_글은_404다() throws Exception {
        mockMvc.perform(get(PUBLIC_URL + "/{postId}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND_EXCEPTION"));
        update(writer, Long.MAX_VALUE, body("제목", "내용")).andExpect(status().isNotFound());
        perform(delete(URL + "/{postId}", Long.MAX_VALUE), writer).andExpect(status().isNotFound());
    }

    @Test
    void 작성자는_글을_고치고_지울_수_있다() throws Exception {
        Post post = savePost(writer, "제목", "내용");

        update(writer, post.getId(), body("새 제목", "새 내용"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("새 제목"))
                .andExpect(jsonPath("$.content").value("새 내용"));
        perform(delete(URL + "/{postId}", post.getId()), writer).andExpect(status().isNoContent());

        entityManager.flush();
        assertThat(postRepository.existsById(post.getId())).isFalse();
    }

    @Test
    void 남의_글은_고치거나_지울_수_없다() throws Exception {
        Post post = savePost(writer, "제목", "내용");

        update(reader, post.getId(), body("새 제목", "새 내용")).andExpect(status().isForbidden());
        perform(delete(URL + "/{postId}", post.getId()), reader).andExpect(status().isForbidden());

        assertThat(postRepository.findById(post.getId()).orElseThrow().getTitle())
                .isEqualTo("제목");
    }

    @Test
    void 차단한_사이면_누가_막았든_서로의_글이_보이지_않는다() throws Exception {
        Post writerPost = savePost(writer, MARK, "내용");
        Post readerPost = savePost(reader, MARK, "내용");
        memberBlockService.createBlock(writer.getId(), reader.getId());

        expectOnlyMine(reader, readerPost, writerPost);
        expectOnlyMine(writer, writerPost, readerPost);
        mockMvc.perform(get(PUBLIC_URL).param("keyword", MARK)).andExpect(jsonPath("$.items", hasSize(2)));
    }

    private void expectOnlyMine(Member member, Post mine, Post hidden) throws Exception {
        perform(get(PUBLIC_URL).param("keyword", MARK), member)
                .andExpect(jsonPath("$.items[*].postId", contains(mine.getId().intValue())));
        perform(get(PUBLIC_URL + "/{postId}", hidden.getId()), member)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 탈퇴한_회원의_글은_이름을_가리고_2주가_지나면_지운다() throws Exception {
        Post writerPost = savePost(writer, MARK, "내용");
        Post readerPost = savePost(reader, MARK, "내용");
        writer.withdraw(LocalDateTime.now());

        perform(get(PUBLIC_URL + "/{postId}", writerPost.getId()), reader)
                .andExpect(jsonPath("$.author.memberId").value(nullValue()))
                .andExpect(jsonPath("$.author.nickname").value("탈퇴한 사용자"));

        Member withdrawn = memberRepository.findById(writer.getId()).orElseThrow();
        ReflectionTestUtils.setField(withdrawn, "deletedAt", LocalDateTime.now().minusDays(15));
        memberService.clearWithdrawnMembers(LocalDateTime.now());
        entityManager.clear();

        assertThat(postRepository.existsById(writerPost.getId())).isFalse();
        assertThat(postRepository.existsById(readerPost.getId())).isTrue();
    }
}
