package com.readme.domain.member.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// 스프링 없이 검사기만 만들어서 여러 닉네임을 빠르게 확인한다
class BannedNicknameCheckerTest {

    private final BannedNicknameChecker checker = new BannedNicknameChecker();

    @ParameterizedTest
    @ValueSource(
            strings = {
                "관리자",
                "Ad Min01",
                "관 1 리자", // 사칭: 공백·숫자·대소문자
                "씻빨련아",
                "시1발",
                "씨@발",
                "쒸발",
                "씨팔",
                "십팔놈",
                "시바", // 시발 변형
                "뼝신",
                "병1신",
                "븅신", // 병신 변형
                "존나",
                "쫀나",
                "졸라",
                "찌랄", // 존나·지랄 변형
                "쌔끼",
                "개새기", // 새끼 변형
                "니애미",
                "느금마",
                "에미",
                "애비",
                "엠창", // 부모 욕
                "창녀",
                "걸레",
                "ㅅㅂ",
                "ㅄ",
                "Fuck" // 그 밖의 욕
            })
    void 금칙어와_변형을_막는다(String nickname) {
        assertThat(checker.containsBannedWord(nickname)).as(nickname).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"평범한닉", "개발자", "바다사랑", "코딩왕", "뉴스봇", "dev2026"})
    void 평범한_닉네임은_통과한다(String nickname) {
        assertThat(checker.containsBannedWord(nickname)).as(nickname).isFalse();
    }
}
