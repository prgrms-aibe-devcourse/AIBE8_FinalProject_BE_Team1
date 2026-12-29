package grep.teum.domain.job.enums;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * 공고 본문에서 찾는 기술스택. Spring(봄), Go(가다)처럼 일반 단어와 겹치는 이름이 많아 대소문자를 구분한다.
 */
public enum JobStack {
    JAVA("Java", "\\bJava\\b"),
    KOTLIN("Kotlin", "Kotlin"),
    SPRING("Spring", "\\bSpring\\b|SpringBoot"),
    JPA("JPA", "\\bJPA\\b"),
    PYTHON("Python", "Python"),
    // "Go Further Together" 같은 문장을 빼려고 다른 기술과 나란히 적힌 것만 본다
    GO("Go", "\\bGolang\\b|(?:[,/(] ?|\\bor |\\band )Go\\b(?!-)|\\bGo\\b(?= ?[,/)]| 기반| 언어)"),
    NODE_JS("Node.js", "\\bNode\\.?(js|JS)\\b"),
    CPP("C++", "\\bC\\+\\+"),
    RUST("Rust", "\\bRust\\b"),
    TYPESCRIPT("TypeScript", "Type[Ss]cript"),
    JAVASCRIPT("JavaScript", "Java[Ss]cript"),
    REACT("React", "\\bReact\\b(?![- ]Native)"),
    NEXT_JS("Next.js", "\\bNext\\.?(js|JS)\\b"),
    VUE_JS("Vue.js", "\\bVue\\b"),
    SWIFT("Swift", "\\bSwift(UI)?\\b"),
    REACT_NATIVE("React Native", "\\bReact[- ]Native\\b"),
    FLUTTER("Flutter", "\\bFlutter\\b"),
    MYSQL("MySQL", "MySQL"),
    POSTGRESQL("PostgreSQL", "Postgre(s|SQL)"),
    MONGODB("MongoDB", "MongoDB"),
    REDIS("Redis", "Redis"),
    ELASTICSEARCH("Elasticsearch", "Elastic ?[Ss]earch"),
    KAFKA("Kafka", "Kafka"),
    SPARK("Spark", "\\bSpark\\b"),
    AIRFLOW("Airflow", "Airflow"),
    PYTORCH("PyTorch", "Py[Tt]orch"),
    TENSORFLOW("TensorFlow", "Tensor[Ff]low"),
    DOCKER("Docker", "Docker"),
    KUBERNETES("Kubernetes", "Kubernetes|\\b[Kk]8s\\b"),
    TERRAFORM("Terraform", "Terraform"),
    AWS("AWS", "\\bAWS\\b"),
    GCP("GCP", "\\bGCP\\b|Google Cloud"),
    AZURE("Azure", "\\bAzure\\b");

    @Getter
    private final String label;

    private final Pattern pattern;

    JobStack(String label, String regex) {
        this.label = label;
        this.pattern = Pattern.compile(regex);
    }

    public static Set<JobStack> findAllIn(String text) {
        return Arrays.stream(values())
                .filter(stack -> stack.pattern.matcher(text).find())
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(JobStack.class)));
    }
}
