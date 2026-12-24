package grep.teum.domain.chat.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ChatNicknameGeneratorTest {

    private final ChatNicknameGenerator chatNicknameGenerator = new ChatNicknameGenerator();

    @Test
    void 익명_이름은_형용사와_개발_단어를_이어_만든다() {
        // when
        String nickname = chatNicknameGenerator.generate();

        // then
        assertThat(nickname).matches("[가-힣]+ [가-힣]+");
    }

    @Test
    void 익명_이름은_컬럼_길이인_20자를_넘지_않는다() {
        // when
        Stream<String> nicknames =
                Stream.generate(chatNicknameGenerator::generate).limit(10_000);

        // then
        assertThat(nicknames).allMatch(nickname -> nickname.length() <= 20);
    }
}
