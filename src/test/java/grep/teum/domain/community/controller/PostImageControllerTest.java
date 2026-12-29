package grep.teum.domain.community.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.entity.PostImage;
import grep.teum.domain.community.enums.PostImageType;
import grep.teum.domain.community.repository.PostImageRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.community.service.PostImageModerator;
import grep.teum.domain.community.service.PostImageService;
import grep.teum.domain.community.service.PostImageStorage;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.security.JwtProvider;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PostImageControllerTest {

    private static final String URL = "/api/posts/images";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1};

    // AWS에 요청하지 않는다
    @MockitoBean
    private PostImageModerator postImageModerator;

    @MockitoBean
    private PostImageStorage postImageStorage;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PostImageRepository postImageRepository;

    @Autowired
    private PostImageService postImageService;

    @Autowired
    private EntityManager entityManager;

    private Member writer;
    private Member other;

    @BeforeEach
    void setUp() {
        writer = memberRepository.save(Member.createByEmail("image-writer@test.com", "pw", "사진올린이", "POSTIMG001"));
        other = memberRepository.save(Member.createByEmail("image-other@test.com", "pw", "다른사람", "POSTIMG002"));
        given(postImageStorage.createUrl(anyString()))
                .willAnswer(invocation -> "https://image.test/" + invocation.getArgument(0));
    }

    private ResultActions perform(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mockMvc.perform(request.header(
                HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(writer.getId(), "USER")));
    }

    private ResultActions upload(byte[] file) throws Exception {
        return perform(multipart(URL).file(new MockMultipartFile("file", "a.jpg", "image/jpeg", file)));
    }

    private ResultActions create(Long... imageIds) throws Exception {
        return perform(
                post("/api/posts").contentType(MediaType.APPLICATION_JSON).content(body(imageIds)));
    }

    private ResultActions update(Post post, Long... imageIds) throws Exception {
        return perform(patch("/api/posts/{postId}", post.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(imageIds)));
    }

    private static String body(Long... imageIds) {
        String ids = Arrays.stream(imageIds).map(String::valueOf).collect(Collectors.joining(","));
        return "{\"title\":\"제목\",\"content\":\"내용\",\"imageIds\":[%s]}".formatted(ids);
    }

    private PostImage saveImage(Member member, String key) {
        return postImageRepository.save(new PostImage(member.getId(), key));
    }

    private Post savePostWith(PostImage... images) {
        Post post = postRepository.save(new Post(writer.getId(), "제목", "내용", null));
        IntStream.range(0, images.length).forEach(order -> images[order].attach(post.getId(), order));
        return post;
    }

    private Long findPostId(Long imageId) {
        entityManager.flush();
        entityManager.clear();
        return postImageRepository.findById(imageId).orElseThrow().getPostId();
    }

    @Test
    void 사진을_올리면_저장하고_번호와_주소를_돌려준다() throws Exception {
        upload(PNG)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.imageId").isNumber())
                .andExpect(jsonPath("$.url").isNotEmpty());

        verify(postImageStorage).save(startsWith("posts/"), eq(PNG), eq(PostImageType.PNG));
    }

    @Test
    void 로그인하지_않으면_사진을_올릴_수_없다() throws Exception {
        mockMvc.perform(multipart(URL).file(new MockMultipartFile("file", JPEG)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 이름과_종류를_속여도_사진이_아닌_파일은_올릴_수_없다() throws Exception {
        upload("<html></html>".getBytes())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_POST_IMAGE_EXCEPTION"));

        verify(postImageModerator, never()).isAdult(any(), any());
    }

    @Test
    void 파일이_없으면_400을_준다() throws Exception {
        perform(multipart(URL))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_EXCEPTION"));
    }

    @Test
    void 음란_사진은_저장하지_않는다() throws Exception {
        given(postImageModerator.isAdult(JPEG, PostImageType.JPEG)).willReturn(true);

        upload(JPEG)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ADULT_POST_IMAGE_EXCEPTION"));

        verify(postImageStorage, never()).save(any(), any(), any());
    }

    @Test
    void 검사하지_못한_사진은_저장하지_않는다() throws Exception {
        given(postImageModerator.isAdult(JPEG, PostImageType.JPEG))
                .willThrow(new BusinessException(ErrorCode.POST_IMAGE_UNAVAILABLE_EXCEPTION));

        upload(JPEG).andExpect(status().isServiceUnavailable());

        verify(postImageStorage, never()).save(any(), any(), any());
    }

    @Test
    void 거절된_사진까지_합쳐_하루에_30장까지만_올릴_수_있다() throws Exception {
        IntStream.range(0, 29).forEach(i -> saveImage(writer, "posts/" + i));
        given(postImageModerator.isAdult(JPEG, PostImageType.JPEG)).willReturn(true);
        upload(JPEG).andExpect(status().isBadRequest());

        upload(JPEG)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("POST_IMAGE_LIMIT_EXCEPTION"));
    }

    @Test
    void 글을_쓸_때_보낸_순서대로_사진이_붙는다() throws Exception {
        PostImage first = saveImage(writer, "posts/1");
        PostImage second = saveImage(writer, "posts/2");

        create(second.getId(), first.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath(
                        "$.images[*].imageId",
                        contains(second.getId().intValue(), first.getId().intValue())))
                .andExpect(jsonPath("$.images[0].url").value("https://image.test/posts/2"));
    }

    @Test
    void 사진_번호를_빼면_사진이_없는_글이_된다() throws Exception {
        perform(post("/api/posts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"제목\",\"content\":\"내용\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.images", hasSize(0)));
    }

    @Test
    void 사진은_5장까지만_붙일_수_있다() throws Exception {
        create(1L, 2L, 3L, 4L, 5L, 6L)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.imageIds").value("사진은 5장까지 붙일 수 있습니다."));
    }

    @Test
    void 남이_올린_사진이나_다른_글의_사진이나_같은_사진_두_번은_붙일_수_없다() throws Exception {
        PostImage others = saveImage(other, "posts/1");
        PostImage used = saveImage(writer, "posts/2");
        savePostWith(used);
        PostImage mine = saveImage(writer, "posts/3");

        create(others.getId()).andExpect(status().isNotFound());
        create(used.getId()).andExpect(status().isNotFound());
        create(mine.getId(), mine.getId())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_IMAGE_NOT_FOUND_EXCEPTION"));
    }

    @Test
    void 글을_고치면_뺀_사진은_떨어지고_남은_사진은_새_순서로_보인다() throws Exception {
        PostImage first = saveImage(writer, "posts/1");
        PostImage second = saveImage(writer, "posts/2");
        Post post = savePostWith(first, second);
        PostImage added = saveImage(writer, "posts/3");

        update(post, added.getId(), second.getId()).andExpect(status().isOk());

        perform(get("/api/public/posts/{postId}", post.getId()))
                .andExpect(jsonPath(
                        "$.images[*].imageId",
                        contains(added.getId().intValue(), second.getId().intValue())));
        assertThat(findPostId(first.getId())).isNull();
    }

    @Test
    void 글을_지우면_사진은_떨어져서_정리_대상이_된다() throws Exception {
        PostImage image = saveImage(writer, "posts/1");
        Post post = savePostWith(image);

        perform(delete("/api/posts/{postId}", post.getId())).andExpect(status().isNoContent());

        assertThat(findPostId(image.getId())).isNull();
        assertThat(postImageService.getUnusedImages(LocalDateTime.now().plusMinutes(1)))
                .extracting(PostImage::getId)
                .contains(image.getId());
    }

    @Test
    void 정리는_올린_지_오래된_붙지_않은_사진만_찾는다() {
        PostImage unused = saveImage(writer, "posts/1");
        PostImage used = saveImage(writer, "posts/2");
        savePostWith(used);
        entityManager.flush();

        List<Long> found = postImageService.getUnusedImages(LocalDateTime.now().plusMinutes(1)).stream()
                .map(PostImage::getId)
                .toList();

        assertThat(found).contains(unused.getId()).doesNotContain(used.getId());
        assertThat(postImageService.getUnusedImages(LocalDateTime.now().minusDays(1)))
                .extracting(PostImage::getId)
                .doesNotContain(unused.getId());
    }

    @Test
    void 정리하는_사이_글에_붙은_사진은_지우지_않는다() {
        PostImage image = saveImage(writer, "posts/1");
        savePostWith(image);
        entityManager.flush();

        postImageService.deleteUnusedImage(image);

        verify(postImageStorage, never()).delete(any());
    }

    @Test
    void S3에서_지우지_못하면_예외가_나서_다음_날_다시_지운다() {
        PostImage image = saveImage(writer, "posts/1");
        entityManager.flush();
        willThrow(new IllegalStateException("S3 오류")).given(postImageStorage).delete("posts/1");

        assertThatThrownBy(() -> postImageService.deleteUnusedImage(image)).isInstanceOf(IllegalStateException.class);
    }
}
