package com.readme.domain.member.validation;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 닉네임에 금칙어가 들어 있는지 검사한다. 목록은 resources의 두 파일에 있어 코드를 고치지 않고 추가한다.
 * <ul>
 *   <li>banned-nicknames.txt: 단어. 공백·숫자·특수문자를 지운 닉네임에 들어 있으면 막는다
 *   <li>banned-nickname-patterns.txt: 정규식. 닉네임을 자음·모음으로 쪼갠 뒤 검사해 받침·소리 변형을 막는다
 * </ul>
 */
@Component
public class BannedNicknameChecker {

    private static final String WORDS_FILE = "banned-nicknames.txt";
    private static final String PATTERNS_FILE = "banned-nickname-patterns.txt";
    // 한글 음절, 한글 자음·모음, 영문 소문자만 남긴다 ("시1발", "씨@발" → "시발", "씨발")
    private static final Pattern NOT_LETTER = Pattern.compile("[^가-힣ㄱ-ㅎㅏ-ㅣa-z]");

    private static final char FIRST_SYLLABLE = '가';
    private static final char LAST_SYLLABLE = '힣';
    private static final String INITIALS = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
    private static final String MEDIALS = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
    // 첫 칸은 받침 없음
    private static final String FINALS = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";

    private final List<String> bannedWords;
    private final List<Pattern> bannedPatterns;

    public BannedNicknameChecker() {
        this.bannedWords = readLines(WORDS_FILE).stream()
                .map(BannedNicknameChecker::lettersOnly)
                .toList();
        this.bannedPatterns =
                readLines(PATTERNS_FILE).stream().map(Pattern::compile).toList();
    }

    public boolean containsBannedWord(String nickname) {
        String letters = lettersOnly(nickname);
        if (bannedWords.stream().anyMatch(letters::contains)) {
            return true;
        }
        String jamo = toJamo(letters);
        return bannedPatterns.stream().anyMatch(pattern -> pattern.matcher(jamo).find());
    }

    private static String lettersOnly(String text) {
        return NOT_LETTER.matcher(text.toLowerCase()).replaceAll("");
    }

    // "씻빨" → "ㅆㅣㅅㅃㅏㄹ". 한글 음절은 (초성 × 21 + 중성) × 28 + 종성 순서로 번호가 매겨져 있다
    private static String toJamo(String text) {
        StringBuilder jamo = new StringBuilder();
        for (char letter : text.toCharArray()) {
            if (letter < FIRST_SYLLABLE || letter > LAST_SYLLABLE) {
                jamo.append(letter);
                continue;
            }
            int index = letter - FIRST_SYLLABLE;
            jamo.append(INITIALS.charAt(index / (21 * 28)));
            jamo.append(MEDIALS.charAt(index % (21 * 28) / 28));
            int finalIndex = index % 28;
            if (finalIndex > 0) {
                jamo.append(FINALS.charAt(finalIndex));
            }
        }
        return jamo.toString();
    }

    private static List<String> readLines(String fileName) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ClassPathResource(fileName).getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("금칙어 파일을 읽을 수 없습니다: " + fileName, e);
        }
    }
}
