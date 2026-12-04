package com.readme.domain.member;

import com.readme.domain.member.dto.LoginRequest;
import com.readme.domain.member.dto.LoginResult;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import com.readme.global.security.JwtProvider;
import com.readme.global.security.RefreshTokenStore;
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
    public LoginResult login(LoginRequest request) {
        Member member = memberRepository
                .findByEmail(request.getEmail())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION));
        validateLoginable(member, request.getPassword());

        String accessToken =
                jwtProvider.createAccessToken(member.getId(), member.getRole().name());
        String refreshToken = refreshTokenStore.createRefreshToken(member.getId());
        return new LoginResult(accessToken, refreshToken);
    }

    private void validateLoginable(Member member, String rawPassword) {
        boolean passwordMatches =
                member.getPassword() != null && passwordEncoder.matches(rawPassword, member.getPassword());
        if (!passwordMatches || member.isDeleted()) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED_EXCEPTION);
        }
    }
}
