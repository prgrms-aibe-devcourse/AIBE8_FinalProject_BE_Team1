package grep.teum.domain.news.service.event;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.ko.KoreanAnalyzer;
import org.apache.lucene.analysis.ko.KoreanTokenizer;
import org.apache.lucene.analysis.ko.POS;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.springframework.stereotype.Component;

@Component
public class TitleNounExtractor {

    private static final Set<POS.Tag> NOUN_TAGS = EnumSet.of(POS.Tag.NNG, POS.Tag.NNP, POS.Tag.SL);
    private static final Set<String> STOPWORDS = Set.of("속보", "단독", "종합", "기자", "오늘", "관련", "발표");
    private static final int MIN_LENGTH = 2;
    private static final Pattern BRACKET_TAG = Pattern.compile("[\\[【][^\\]】]*[\\]】]");
    private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}\\s]");

    private final Analyzer analyzer;

    public TitleNounExtractor() {
        this.analyzer = new KoreanAnalyzer(
                null, KoreanTokenizer.DecompoundMode.NONE, EnumSet.complementOf(EnumSet.copyOf(NOUN_TAGS)), false);
        extract("반도체");
    }

    public Set<String> extract(String title) {
        Set<String> nouns = new LinkedHashSet<>();
        try (TokenStream stream = analyzer.tokenStream("title", clean(title))) {
            CharTermAttribute term = stream.addAttribute(CharTermAttribute.class);
            stream.reset();
            while (stream.incrementToken()) {
                String noun = term.toString();
                if (noun.length() >= MIN_LENGTH && !STOPWORDS.contains(noun)) {
                    nouns.add(noun);
                }
            }
            stream.end();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return nouns;
    }

    private String clean(String title) {
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFKC);
        String withoutTags = BRACKET_TAG.matcher(normalized).replaceAll(" ");
        return NOT_WORD.matcher(withoutTags).replaceAll(" ");
    }

    @PreDestroy
    public void close() {
        analyzer.close();
    }
}
