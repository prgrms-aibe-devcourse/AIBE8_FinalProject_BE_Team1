package com.readme.domain.member;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 닉네임에 금칙어가 들어 있는지 검사한다. 목록은 resources/banned-nicknames.txt에 있어 코드를 고치지 않고 추가한다.
 */
@Component
public class BannedNicknameChecker {

    private static final String WORDS_FILE = "banned-nicknames.txt";

    private final List<String> bannedWords;

    public BannedNicknameChecker() {
        this.bannedWords = readWords();
    }

    // "관리 자", "ADMIN"처럼 공백·대소문자를 바꿔도 걸리게 정규화한 뒤 포함 여부를 본다
    public boolean containsBannedWord(String nickname) {
        String normalized = normalize(nickname);
        return bannedWords.stream().anyMatch(normalized::contains);
    }

    private static List<String> readWords() {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ClassPathResource(WORDS_FILE).getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .map(BannedNicknameChecker::normalize)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("금칙어 파일을 읽을 수 없습니다: " + WORDS_FILE, e);
        }
    }

    private static String normalize(String text) {
        return text.replaceAll("\\s", "").toLowerCase();
    }
}
