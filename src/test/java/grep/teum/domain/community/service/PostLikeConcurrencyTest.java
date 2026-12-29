package grep.teum.domain.community.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.community.dto.response.PostLikeResponse;
import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.repository.PostLikeRepository;
import grep.teum.domain.community.repository.PostRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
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

// 여러 트랜잭션이 겹쳐야 해서 @Transactional을 붙이지 않고 직접 지운다
@SpringBootTest
class PostLikeConcurrencyTest {

    private static final int REQUEST_COUNT = 20;

    @Autowired
    private PostLikeService postLikeService;

    @Autowired
    private PostLikeRepository postLikeRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long memberId;
    private Long postId;

    @BeforeEach
    void setUp() {
        memberId = memberRepository
                .save(Member.createByEmail("like-concurrent@test.com", "pw", "동시좋아요", "LIKECON001"))
                .getId();
        postId = postRepository.save(new Post(memberId, "제목", "내용", null)).getId();
    }

    @AfterEach
    void tearDown() {
        postRepository.deleteById(postId);
        memberRepository.deleteById(memberId);
    }

    @Test
    void 동시에_눌러도_한_번만_세고_모두_같은_수를_받는다() throws Exception {
        List<PostLikeResponse> responses = runTogether(IntStream.range(0, REQUEST_COUNT)
                .<Callable<PostLikeResponse>>mapToObj(i -> () -> postLikeService.createLike(memberId, postId))
                .toList());

        assertThat(responses).containsOnly(new PostLikeResponse(1, true));
        assertThat(postLikeRepository.countByPostId(postId)).isEqualTo(1);
    }

    @Test
    void 누르기와_취소가_동시에_섞여도_에러가_없다() throws Exception {
        List<PostLikeResponse> responses = runTogether(IntStream.range(0, REQUEST_COUNT)
                .<Callable<PostLikeResponse>>mapToObj(i -> () -> i % 2 == 0
                        ? postLikeService.createLike(memberId, postId)
                        : postLikeService.deleteLike(memberId, postId))
                .toList());

        assertThat(responses).containsOnly(new PostLikeResponse(1, true), new PostLikeResponse(0, false));
    }

    private List<PostLikeResponse> runTogether(List<Callable<PostLikeResponse>> requests) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(REQUEST_COUNT)) {
            List<Future<PostLikeResponse>> results = executor.invokeAll(requests);
            return results.stream().map(Future::resultNow).toList();
        }
    }
}
