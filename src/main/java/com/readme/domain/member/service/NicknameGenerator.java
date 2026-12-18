package com.readme.domain.member.service;

import com.readme.domain.member.repository.MemberRepository;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 구글로 처음 가입한 회원의 닉네임을 만든다. 가입 뒤 닉네임 변경 API로 바꿀 수 있다.
 */
@Component
@RequiredArgsConstructor
public class NicknameGenerator {

    private static final String GOOGLE_NICKNAME_PREFIX = "user";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;

    // "user" + 숫자 6자리(10자). 이미 있는 닉네임이 나오면 다시 만든다
    public String createGoogleNickname() {
        String nickname;
        do {
            nickname = GOOGLE_NICKNAME_PREFIX + String.format("%06d", RANDOM.nextInt(1_000_000));
        } while (memberRepository.existsByNickname(nickname));
        return nickname;
    }
}
