package grep.teum.domain.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import grep.teum.domain.member.dto.request.LoginRequest;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

// 여러 요청이 각자 트랜잭션으로 동시에 들어오는 경우라 테스트에 @Transactional을 붙이지 않고, 끝나면 직접 지운다
@SpringBootTest
class LoginLockConcurrencyTest {

    private static final int REQUESTS = 10;
    private static final int FAILURES_BEFORE_LOCK = 4;
    private static final String EMAIL = "login-race@test.com";
    private static final String PASSWORD = "password1!";
    private static final String WRONG_PASSWORD = "wrong-password1!";

    @Autowired
    private AuthService authService;

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = memberRepository
                .save(Member.createByEmail(EMAIL, passwordEncoder.encode(PASSWORD), "동시로그인", "LOGINRACE"))
                .getId();
    }

    @AfterEach
    void tearDown() {
        memberRepository.deleteById(memberId);
    }

    @Test
    void 틀린_비밀번호로_동시에_로그인해도_다섯_번째부터_잠근다() throws Exception {
        List<ErrorCode> errorCodes = failAtOnce(() -> login(WRONG_PASSWORD));

        assertLockedFromFifth(errorCodes, ErrorCode.LOGIN_FAILED_EXCEPTION);
        assertThat(errorCodeOf(() -> login(PASSWORD))).isEqualTo(ErrorCode.LOGIN_LOCKED_EXCEPTION);
    }

    @Test
    void 비밀번호_변경에서_동시에_틀려도_다섯_번째부터_잠근다() throws Exception {
        List<ErrorCode> errorCodes =
                failAtOnce(() -> memberService.changePassword(memberId, WRONG_PASSWORD, "new-password1!"));

        assertLockedFromFifth(errorCodes, ErrorCode.PASSWORD_MISMATCH_EXCEPTION);
    }

    @Test
    void 탈퇴에서_동시에_틀려도_다섯_번째부터_잠근다() throws Exception {
        List<ErrorCode> errorCodes = failAtOnce(() -> memberService.withdraw(memberId, WRONG_PASSWORD));

        assertLockedFromFifth(errorCodes, ErrorCode.PASSWORD_MISMATCH_EXCEPTION);
    }

    private void assertLockedFromFifth(List<ErrorCode> errorCodes, ErrorCode mismatch) {
        List<ErrorCode> expected = new ArrayList<>(Collections.nCopies(FAILURES_BEFORE_LOCK, mismatch));
        expected.addAll(Collections.nCopies(REQUESTS - FAILURES_BEFORE_LOCK, ErrorCode.LOGIN_LOCKED_EXCEPTION));
        assertThat(errorCodes).containsExactlyInAnyOrderElementsOf(expected);
    }

    private List<ErrorCode> failAtOnce(ThrowingCallable request) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<ErrorCode> errorCodes = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(REQUESTS)) {
            List<Future<ErrorCode>> results = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return errorCodeOf(request);
                }));
            }
            start.countDown();
            for (Future<ErrorCode> result : results) {
                errorCodes.add(result.get());
            }
        }
        return errorCodes;
    }

    private ErrorCode errorCodeOf(ThrowingCallable request) {
        return catchThrowableOfType(BusinessException.class, request).getErrorCode();
    }

    private void login(String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(EMAIL);
        request.setPassword(password);
        authService.login(request);
    }
}
