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

    // 이메일이 없는지, 비밀번호가 틀렸는지는 구분해서 알려 주지 않는다
    // 탈퇴했다는 사실은 비밀번호까지 맞혔을 때만 알려 준다 (프론트가 「복구하시겠어요?」를 띄운다)
    // 실패 횟수는 예외를 던져도 저장해야 하므로 BusinessException으로는 되돌리지 않는다
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResult login(LoginRequest request) {
        LocalDateTime now = LocalDateTime.now();
        Member member = authenticate(request, now);
        if (member.isDeleted()) {
            throw new BusinessException(
                    member.isRestorable(now) ? ErrorCode.MEMBER_WITHDRAWN_EXCEPTION : ErrorCode.LOGIN_FAILED_EXCEPTION);
        }
        return issueTokens(member);
    }

    // 탈퇴 후 2주 안이면 탈퇴를 취소하고 바로 로그인시킨다
    @Transactional(noRollbackFor = BusinessException.class)
    public LoginResult restore(LoginRequest request) {
        LocalDateTime now = LocalDateTime.now();
        Member member = authenticate(request, now);
        if (!member.isRestorable(now)) {
            throw new BusinessException(ErrorCode.RESTORABLE_MEMBER_NOT_FOUND_EXCEPTION);
        }
        member.restore();
        return issueTokens(member);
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

    // 이메일·잠금·비밀번호를 확인한다. 비밀번호가 맞으면 실패 횟수를 0으로 돌린다
    private Member authenticate(LoginRequest request, LocalDateTime now) {
        Member member = memberRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION));
        validateNotLocked(member, now);
        validatePassword(member, request.getPassword(), now);
        member.resetLoginFailure();
        return member;
    }

    private LoginResult issueTokens(Member member) {
        String accessToken =
                jwtProvider.createAccessToken(member.getId(), member.getRole().name());
        String refreshToken = refreshTokenStore.createRefreshToken(member.getId());
        return new LoginResult(accessToken, refreshToken);
    }

    // 잠겨 있으면 비밀번호가 맞아도 막고, 실패 횟수도 늘리지 않는다
    private void validateNotLocked(Member member, LocalDateTime now) {
        if (member.isLocked(now)) {
            throw lockedException(member);
        }
    }

    private void validatePassword(Member member, String rawPassword, LocalDateTime now) {
        boolean passwordMatches =
                member.getPassword() != null && passwordEncoder.matches(rawPassword, member.getPassword());
        if (!passwordMatches) {
            member.recordLoginFailure(now);
            throw member.isLocked(now)
                    ? lockedException(member)
                    : new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION);
        }
    }

    private BusinessException lockedException(Member member) {
        String unlockAt =
                member.getLockedUntil().truncatedTo(ChronoUnit.SECONDS).toString();
        return new BusinessException(ErrorCode.LOGIN_LOCKED_EXCEPTION, Map.of("unlockAt", unlockAt));
    }
}
