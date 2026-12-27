package grep.teum.domain.job.enums;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JobStackTest {

    @Test
    void 본문에서_기술스택을_찾는다() {
        assertThat(JobStack.findAllIn("Java/Kotlin/Spring 기반 서비스, C++, Python과 Go 기반 엔진, Vue.js, k8s"))
                .containsExactlyInAnyOrder(
                        JobStack.JAVA,
                        JobStack.KOTLIN,
                        JobStack.SPRING,
                        JobStack.CPP,
                        JobStack.PYTHON,
                        JobStack.GO,
                        JobStack.VUE_JS,
                        JobStack.KUBERNETES);
    }

    @Test
    void 이름이_비슷한_기술과_일반_단어를_구분한다() {
        assertThat(JobStack.findAllIn("JavaScript, React Native"))
                .containsExactlyInAnyOrder(JobStack.JAVASCRIPT, JobStack.REACT_NATIVE);
        assertThat(JobStack.findAllIn("Go Further Together. sales and Go-to-market, react to changes in spring"))
                .isEmpty();
    }
}
