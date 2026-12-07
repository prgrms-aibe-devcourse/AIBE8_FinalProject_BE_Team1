package com.readme.domain.member;

import com.readme.domain.member.dto.LoginRequest;
import com.readme.domain.member.dto.LoginResult;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import com.readme.global.security.JwtProvider;
import com.readme.global.security.RefreshTokenStore;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenStore refreshTokenStore;

    // 이메일이 없는지, 비밀번호가 틀렸는지, 탈퇴했는지는 구분해서 알려 주지 않는다
    // 실패 횟수는 예외를 던져도 저장해야 하므로 BusinessException으로는 되돌리지 않는다
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResult login(LoginRequest request) {
        Member member = memberRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION));
        LocalDateTime now = LocalDateTime.now();
        validateNotLocked(member, now);
        validateLoginable(member, request.getPassword(), now);
        member.resetLoginFailure();

        String accessToken =
                jwtProvider.createAccessToken(member.getId(), member.getRole().name());
        String refreshToken = refreshTokenStore.createRefreshToken(member.getId());
        return new LoginResult(accessToken, refreshToken);
    }

    // 쓴 Refresh Token은 지우고 새로 준다. 훔친 토큰을 다시 쓸 수 없게 한다
    public LoginResult reissue(String refreshToken) {
        if (refreshToken == null) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN_EXCEPTION);
        }
        Long memberId = refreshTokenStore
                .getMemberIdAndDelete(refreshToken)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN_EXCEPTION));
        Member member = memberRepository
                .findById(memberId)
                .filter(found -> !found.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN_EXCEPTION));

        String accessToken =
                jwtProvider.createAccessToken(member.getId(), member.getRole().name());
        String newRefreshToken = refreshTokenStore.createRefreshToken(member.getId());
        return new LoginResult(accessToken, newRefreshToken);
    }

    // 이미 로그아웃된 상태(쿠키 없음)도 결과가 같으므로 예외를 던지지 않는다
    public void logout(String refreshToken) {
        if (refreshToken != null) {
            refreshTokenStore.delete(refreshToken);
        }
    }

    // 로그인한 회원에게 비밀번호를 다시 물을 때(탈퇴) 쓴다. 틀린 횟수는 로그인과 함께 세고 똑같이 잠근다
    // 부르는 쪽 트랜잭션에 참여하므로, 여기서도 BusinessException으로 되돌리지 않게 해야 실패 횟수가 저장된다
    @Transactional(noRollbackFor = BusinessException.class)
    public void validatePassword(Member member, String rawPassword) {
        LocalDateTime now = LocalDateTime.now();
        validateNotLocked(member, now);
        if (rawPassword == null || !passwordEncoder.matches(rawPassword, member.getPassword())) {
            member.recordLoginFailure(now);
            throw member.isLocked(now)
                    ? lockedException(member)
                    : new BusinessException(ErrorCode.PASSWORD_MISMATCH_EXCEPTION);
        }
        member.resetLoginFailure();
    }

    // 잠겨 있으면 비밀번호가 맞아도 막고, 실패 횟수도 늘리지 않는다
    private void validateNotLocked(Member member, LocalDateTime now) {
        if (member.isLocked(now)) {
            throw lockedException(member);
        }
    }

    private void validateLoginable(Member member, String rawPassword, LocalDateTime now) {
        boolean passwordMatches =
                member.getPassword() != null && passwordEncoder.matches(rawPassword, member.getPassword());
        if (!passwordMatches) {
            member.recordLoginFailure(now);
            throw member.isLocked(now)
                    ? lockedException(member)
                    : new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION);
        }
        if (member.isDeleted()) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION);
        }
    }

    private BusinessException lockedException(Member member) {
        String unlockAt =
                member.getLockedUntil().truncatedTo(ChronoUnit.SECONDS).toString();
        return new BusinessException(ErrorCode.LOGIN_LOCKED_EXCEPTION, Map.of("unlockAt", unlockAt));
    }
}
