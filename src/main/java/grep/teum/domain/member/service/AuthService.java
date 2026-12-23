package grep.teum.domain.member.service;

import grep.teum.domain.member.dto.LoginResult;
import grep.teum.domain.member.dto.request.LoginRequest;
import grep.teum.domain.member.entity.Member;
import grep.teum.domain.member.repository.MemberRepository;
import grep.teum.global.exception.BusinessException;
import grep.teum.global.exception.ErrorCode;
import grep.teum.global.security.JwtProvider;
import grep.teum.global.security.RefreshTokenStore;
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
    private final FriendCodeGenerator friendCodeGenerator;
    private final NicknameGenerator nicknameGenerator;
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

    // 구글 ID로 회원을 찾고, 처음 온 구글 계정이면 자동으로 가입시킨다
    @Transactional
    public LoginResult googleLogin(String googleId, String email) {
        Member member = memberRepository
                .findByGoogleId(googleId)
                .orElseGet(() -> createGoogleMember(googleId, email.toLowerCase()));

        // 탈퇴한 계정이라면
        if (member.isDeleted()) {
            // 2주가 지났다면 복구 불가능
            if (!member.isRestorable(LocalDateTime.now())) {
                throw new BusinessException(ErrorCode.GOOGLE_LOGIN_FAILED_EXCEPTION);
            }
            // 2주가 안 지났다면 로그인했을 때 바로 복구 가능
            member.restore();
        }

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
                .findByEmailForUpdate(request.getEmail())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION));
        validateNotLocked(member, now);
        validatePassword(member, request.getPassword(), now);
        member.resetLoginFailure();
        return member;
    }

    // 이메일로 가입한 주소면 막는다. 이메일 인증이 없어 자동으로 연결하면, 남의 주소로 먼저 가입해 둔 사람이 계정을 같이 쓸 수 있다
    private Member createGoogleMember(String googleId, String email) {
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.GOOGLE_EMAIL_ALREADY_REGISTERED_EXCEPTION);
        }
        Member member = Member.createByGoogle(
                googleId, email, nicknameGenerator.createGoogleNickname(), friendCodeGenerator.createFriendCode());
        return memberRepository.save(member);
    }

    private LoginResult issueTokens(Member member) {
        String accessToken =
                jwtProvider.createAccessToken(member.getId(), member.getRole().name());
        String refreshToken = refreshTokenStore.createRefreshToken(member.getId());
        return new LoginResult(accessToken, refreshToken);
    }

    // 로그인한 회원에게 비밀번호를 다시 물을 때(비밀번호 변경·탈퇴) 쓴다. 틀린 횟수는 로그인과 함께 세고 똑같이 잠근다
    // 부르는 쪽은 회원을 findByIdForUpdate로 읽어 와야 한다. 그래야 동시에 틀려도 횟수가 빠지지 않는다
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
