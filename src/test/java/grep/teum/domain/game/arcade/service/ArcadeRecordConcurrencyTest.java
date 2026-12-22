package grep.teum.domain.game.arcade.service;

import static org.assertj.core.api.Assertions.assertThat;

import grep.teum.domain.game.arcade.dto.request.ArcadeRecordRequest;
import grep.teum.domain.game.arcade.entity.ArcadeRecord;
import grep.teum.domain.game.arcade.repository.ArcadeRecordRepository;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;

// 여러 요청이 각자 트랜잭션으로 동시에 들어오는 경우라 테스트에 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class ArcadeRecordConcurrencyTest {

    private static final int REQUESTS = 8;

    @Autowired
    private ArcadeRecordService arcadeRecordService;

    @Autowired
    private ArcadeRecordRepository arcadeRecordRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private JsonMapper jsonMapper;

    private Long memberId;

    @AfterEach
    void tearDown() {
        arcadeRecordRepository.deleteAll(arcadeRecordRepository.findAllByMemberId(memberId));
        memberRepository.deleteById(memberId);
    }

    @Test
    void 처음_끝낸_판이_동시에_여러_개_와도_기록은_하나에_판_수가_빠짐없이_오른다() throws Exception {
        memberId = memberRepository
                .save(Member.createByEmail("arcade-race@test.com", "pw", "동시게임", "ARCADERACE"))
                .getId();

        int successCount = runAtOnce(score -> arcadeRecordService.saveRecord(memberId, requestOf(score)));

        assertThat(successCount).isEqualTo(REQUESTS);
        List<ArcadeRecord> records = arcadeRecordRepository.findAllByMemberId(memberId);
        assertThat(records).singleElement().satisfies(record -> {
            assertThat(record.getPlayCount()).isEqualTo(REQUESTS);
            assertThat(record.getBestScore()).isEqualTo(REQUESTS);
        });
    }

    // 점수 1부터 REQUESTS까지 판을 하나씩 동시에 남긴다. 가장 높은 점수가 최고 기록으로 남아야 한다
    private ArcadeRecordRequest requestOf(int score) {
        return jsonMapper.readValue(
                "{\"game\":\"PORT\",\"score\":%d,\"elapsedMs\":1000}".formatted(score), ArcadeRecordRequest.class);
    }

    // 요청 REQUESTS개를 한꺼번에 출발시키고, 성공한 수를 센다. 요청마다 1부터 차례로 번호를 준다
    private int runAtOnce(IntConsumer request) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 1; i <= REQUESTS; i++) {
            int number = i;
            results.add(executor.submit(() -> {
                start.await();
                request.accept(number);
                return true;
            }));
        }
        start.countDown();
        int successCount = 0;
        for (Future<Boolean> result : results) {
            successCount += result.get() ? 1 : 0;
        }
        executor.shutdown();
        return successCount;
    }
}
