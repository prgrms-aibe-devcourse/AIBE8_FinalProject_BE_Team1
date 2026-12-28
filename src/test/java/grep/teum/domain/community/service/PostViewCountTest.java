package grep.teum.domain.community.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.community.entity.Post;
import grep.teum.domain.community.repository.PostRepository;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// 여러 트랜잭션이 겹쳐야 해서 @Transactional을 붙이지 않고 직접 지운다
@SpringBootTest
class PostViewCountTest {

    private static final long WRITER_ID = Long.MAX_VALUE;

    @Autowired
    private PostService postService;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Long postId;

    @BeforeEach
    void setUp() {
        postId = postRepository.save(new Post(WRITER_ID, "제목", "내용", null)).getId();
    }

    @AfterEach
    void tearDown() {
        postRepository.deleteById(postId);
    }

    @Test
    void 동시에_조회해도_조회수가_빠지지_않는다() throws Exception {
        int viewers = 20;
        Callable<Object> view = () -> postService.viewPost(null, postId);
        try (ExecutorService executor = Executors.newFixedThreadPool(viewers)) {
            List<Future<Object>> results = executor.invokeAll(
                    IntStream.range(0, viewers).mapToObj(i -> view).toList());
            for (Future<Object> result : results) result.get();
        }

        assertThat(getPost().getViewCount()).isEqualTo(viewers);
    }

    @Test
    void 글을_고치는_동안_오른_조회수를_덮어쓰지_않는다() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Post post = getPost();
            try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
                executor.submit(() -> postService.viewPost(null, postId));
            }
            post.update("새 제목", "내용", null);
        });

        assertThat(getPost().getTitle()).isEqualTo("새 제목");
        assertThat(getPost().getViewCount()).isEqualTo(1);
    }

    private Post getPost() {
        return postRepository.findById(postId).orElseThrow();
    }
}
