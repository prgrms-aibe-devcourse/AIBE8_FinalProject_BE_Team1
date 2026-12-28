package grep.teum.domain.community.validation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 글·댓글에 욕설이 들어 있는지 검사하고, 채팅에서는 욕설만 별표로 가린다. 규칙은 resources의 profanity-patterns.txt에 있어 코드를 고치지 않고 추가한다.
 * 닉네임 검사기(BannedNicknameChecker)는 공백까지 지우고 검사해서 "다시 발표" 같은 문장도 막으므로 여기에 쓰지 않는다.
 */
@Component
public class ProfanityChecker {

    private static final String PATTERNS_FILE = "profanity-patterns.txt";
    private static final String LETTER = "[가-힣ㄱ-ㅎㅏ-ㅣa-z]";
    // 글자 사이에 끼운 숫자·특수문자 ("씨1발", "씨@발"). "오후7시발 열차"의 7은 시각이라 "시" 앞에서는 지우지 않는다
    private static final Pattern INSERTED_SYMBOLS =
            Pattern.compile("(?<=" + LETTER + ")[^가-힣ㄱ-ㅎㅏ-ㅣa-z\\s]+(?!시)(?=" + LETTER + ")", Pattern.CASE_INSENSITIVE);

    private final List<Pattern> profanityPatterns = readPatterns();

    public boolean containsProfanity(String text) {
        String letters = removeInsertedSymbols(text);
        return profanityPatterns.stream()
                .anyMatch(pattern -> pattern.matcher(letters).find());
    }

    // "야 씨1발 뭐해" → "야 *** 뭐해". 사이에 끼운 글자도 가리고, 가린 글자 수만큼 별표를 넣는다
    public String maskProfanity(String text) {
        String letters = removeInsertedSymbols(text);
        int[] positions = findLetterPositions(text);
        BitSet masked = new BitSet();

        for (Pattern pattern : profanityPatterns) {
            Matcher matcher = pattern.matcher(letters);
            while (matcher.find()) {
                masked.set(positions[matcher.start()], positions[matcher.end() - 1] + 1);
            }
        }
        return replaceWithStars(text, masked);
    }

    private static String removeInsertedSymbols(String text) {
        return INSERTED_SYMBOLS.matcher(text).replaceAll("");
    }

    // 끼운 글자를 지운 문장의 i번째 글자가 원래 문장에서 몇 번째였는지
    private static int[] findLetterPositions(String text) {
        BitSet inserted = new BitSet();
        INSERTED_SYMBOLS.matcher(text).results().forEach(symbol -> inserted.set(symbol.start(), symbol.end()));
        return IntStream.range(0, text.length()).filter(i -> !inserted.get(i)).toArray();
    }

    // 이모지는 char 두 개라서 코드 포인트로 세어야 별표가 하나만 들어간다
    private static String replaceWithStars(String text, BitSet masked) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i = text.offsetByCodePoints(i, 1)) {
            result.appendCodePoint(masked.get(i) ? '*' : text.codePointAt(i));
        }
        return result.toString();
    }

    private static List<Pattern> readPatterns() {
        try {
            return new ClassPathResource(PATTERNS_FILE)
                    .getContentAsString(StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> Pattern.compile(line, Pattern.CASE_INSENSITIVE))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("욕설 규칙 파일을 읽을 수 없습니다: " + PATTERNS_FILE, e);
        }
    }
}
