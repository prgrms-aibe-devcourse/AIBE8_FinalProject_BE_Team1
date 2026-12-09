package com.readme.domain.member.service;

import com.readme.domain.member.dto.request.SignupRequest;
import com.readme.domain.member.dto.response.AvailabilityResponse;
import com.readme.domain.member.dto.response.MemberResponse;
import com.readme.domain.member.entity.Member;
import com.readme.domain.member.mapper.MemberMapper;
import com.readme.domain.member.repository.MemberRepository;
import com.readme.domain.member.validation.BannedNicknameChecker;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import com.readme.global.security.RefreshTokenStore;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private static final String FRIEND_CODE_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int FRIEND_CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;
    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final BannedNicknameChecker bannedNicknameChecker;
    private final RefreshTokenStore refreshTokenStore;
    private final AuthService authService;

    public MemberResponse getMyInfo(Long memberId) {
        return memberMapper.toResponse(getMember(memberId));
    }

    // 다른 도메인도 회원을 가져올 때 이 메서드를 쓴다 (MemberRepository를 직접 부르지 않는다)
    public Member getMember(Long memberId) {
        return memberRepository
                .findById(memberId)
                .filter(member -> !member.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND_EXCEPTION));
    }

    // 탈퇴 후 2주가 안 지난 회원도 아직 이메일·닉네임을 갖고 있으므로 쓸 수 없다고 답한다
    public AvailabilityResponse checkEmail(String email) {
        return new AvailabilityResponse(!memberRepository.existsByEmail(email));
    }

    public AvailabilityResponse checkNickname(String nickname) {
        boolean available =
                !bannedNicknameChecker.containsBannedWord(nickname) && !memberRepository.existsByNickname(nickname);
        return new AvailabilityResponse(available);
    }

    @Transactional
    public MemberResponse createMember(SignupRequest request) {
        validateNewEmail(request.getEmail());
        validateNewNickname(request.getNickname());

        Member member = Member.createByEmail(
                request.getEmail(),
                passwordEncoder.encode(request.getPassword()),
                request.getNickname(),
                createFriendCode());
        return memberMapper.toResponse(memberRepository.save(member));
    }

    // 탈퇴하고 2주 안이면 이메일이 아직 남아 있다 → 다시 가입하지 못하게 따로 알려 준다
    private void validateNewEmail(String email) {
        memberRepository.findByEmail(email).ifPresent(member -> {
            throw new BusinessException(
                    member.isDeleted() ? ErrorCode.WITHDRAWN_EMAIL_EXCEPTION : ErrorCode.DUPLICATE_EMAIL_EXCEPTION);
        });
    }

    // 같은 닉네임이면 바꾸지 않는다 (7일 제한도 시작하지 않는다)
    @Transactional
    public MemberResponse changeNickname(Long memberId, String nickname) {
        Member member = getMember(memberId);
        if (nickname.equals(member.getNickname())) {
            return memberMapper.toResponse(member);
        }
        LocalDateTime now = LocalDateTime.now();
        validateNicknameChangeable(member, now);
        validateNewNickname(nickname);
        member.changeNickname(nickname, now);
        return memberMapper.toResponse(member);
    }

    // 바꾸면 모든 기기에서 로그아웃된다. 구글로만 가입한 회원은 바꿀 비밀번호가 없다
    // 현재 비밀번호를 틀린 횟수는 로그인과 함께 세므로 BusinessException으로는 되돌리지 않는다
    @Transactional(noRollbackFor = BusinessException.class)
    public void changePassword(Long memberId, String currentPassword, String newPassword) {
        Member member = getMember(memberId);
        if (member.getPassword() == null) {
            throw new BusinessException(ErrorCode.PASSWORD_NOT_SET_EXCEPTION);
        }
        authService.validatePassword(member, currentPassword);
        member.changePassword(passwordEncoder.encode(newPassword));
        refreshTokenStore.deleteAll(memberId);
    }

    // 비밀번호를 틀린 횟수는 예외를 던져도 저장해야 하므로 BusinessException으로는 되돌리지 않는다
    @Transactional(noRollbackFor = BusinessException.class)
    public void withdraw(Long memberId, String rawPassword) {
        Member member = getMember(memberId);
        // 구글로만 가입한 회원은 비밀번호가 없어서 확인하지 않는다
        if (member.getPassword() != null) {
            authService.validatePassword(member, rawPassword);
        }
        member.withdraw(LocalDateTime.now());
        refreshTokenStore.deleteAll(memberId);
    }

    // 매일 스케줄러가 부른다. 탈퇴한 지 2주가 지난 회원의 개인정보를 비운다
    @Transactional
    public int clearWithdrawnMembers(LocalDateTime now) {
        List<Member> members =
                memberRepository.findAllByDeletedAtBeforeAndEmailIsNotNull(now.minus(Member.WITHDRAWAL_GRACE_PERIOD));
        members.forEach(Member::clearPersonalInfo);
        return members.size();
    }

    private void validateNicknameChangeable(Member member, LocalDateTime now) {
        if (!member.canChangeNickname(now)) {
            String changeableAt = member.getNicknameChangeableAt()
                    .truncatedTo(ChronoUnit.SECONDS)
                    .toString();
            throw new BusinessException(
                    ErrorCode.NICKNAME_CHANGE_TOO_SOON_EXCEPTION, Map.of("changeableAt", changeableAt));
        }
    }

    private void validateNewNickname(String nickname) {
        if (bannedNicknameChecker.containsBannedWord(nickname)) {
            throw new BusinessException(ErrorCode.BANNED_NICKNAME_EXCEPTION);
        }
        if (memberRepository.existsByNickname(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME_EXCEPTION);
        }
    }

    // 친구 요청을 보낼 때 입력하는 코드. 이미 있는 코드가 나오면 다시 만든다
    private String createFriendCode() {
        String friendCode;
        do {
            StringBuilder builder = new StringBuilder(FRIEND_CODE_LENGTH);
            for (int i = 0; i < FRIEND_CODE_LENGTH; i++) {
                builder.append(FRIEND_CODE_CHARACTERS.charAt(RANDOM.nextInt(FRIEND_CODE_CHARACTERS.length())));
            }
            friendCode = builder.toString();
        } while (memberRepository.existsByFriendCode(friendCode));
        return friendCode;
    }
}
