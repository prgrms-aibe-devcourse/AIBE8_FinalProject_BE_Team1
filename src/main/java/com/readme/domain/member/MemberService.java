package com.readme.domain.member;

import com.readme.domain.member.dto.AvailabilityResponse;
import com.readme.domain.member.dto.MemberResponse;
import com.readme.domain.member.dto.SignupRequest;
import com.readme.global.exception.BusinessException;
import com.readme.global.exception.ErrorCode;
import java.security.SecureRandom;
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

    private void validateNewEmail(String email) {
        if (memberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL_EXCEPTION);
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
