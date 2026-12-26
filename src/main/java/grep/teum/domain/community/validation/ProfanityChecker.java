package grep.teum.domain.community.validation;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * 글·댓글에 욕설이 들어 있는지 검사한다. 규칙은 resources의 profanity-patterns.txt에 있어 코드를 고치지 않고 추가한다.
 * 닉네임 검사기(BannedNicknameChecker)는 공백까지 지우고 검사해서 "다시 발표" 같은 문장도 막으므로 여기에 쓰지 않는다.
 */
@Component
public class ProfanityChecker {

    private static final String PATTERNS_FILE = "profanity-patterns.txt";
    private static final String LETTER = "[가-힣ㄱ-ㅎㅏ-ㅣa-z]";
    // 글자 사이에 끼운 숫자·특수문자 ("씨1발", "씨@발"). "오후7시발 열차"의 7은 시각이라 "시" 앞에서는 지우지 않는다
    private static final Pattern INSERTED_SYMBOLS =
            Pattern.compile("(?<=" + LETTER + ")[^가-힣ㄱ-ㅎㅏ-ㅣa-z\\s]+(?!시)(?=" + LETTER + ")");

    private final List<Pattern> profanityPatterns = readPatterns();

    public boolean containsProfanity(String text) {
        String letters = INSERTED_SYMBOLS.matcher(text.toLowerCase()).replaceAll("");
        return profanityPatterns.stream()
                .anyMatch(pattern -> pattern.matcher(letters).find());
    }

    private static List<Pattern> readPatterns() {
        try {
            return new ClassPathResource(PATTERNS_FILE)
                    .getContentAsString(StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(Pattern::compile)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("욕설 규칙 파일을 읽을 수 없습니다: " + PATTERNS_FILE, e);
        }
    }
}
