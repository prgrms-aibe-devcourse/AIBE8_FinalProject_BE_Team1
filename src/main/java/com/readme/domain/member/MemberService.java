package com.readme.domain.member;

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
