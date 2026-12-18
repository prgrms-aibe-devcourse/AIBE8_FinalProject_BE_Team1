package com.readme.domain.member.service;

import com.readme.domain.member.repository.MemberRepository;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 친구 코드를 만든다. 이메일 가입(MemberService)과 구글 가입(AuthService)이 같이 쓴다.
 */
@Component
@RequiredArgsConstructor
public class FriendCodeGenerator {

    private static final String FRIEND_CODE_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int FRIEND_CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;

    // 친구 요청을 보낼 때 입력하는 코드. 이미 있는 코드가 나오면 다시 만든다
    public String createFriendCode() {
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
