package grep.teum.domain.job.service;

import grep.teum.domain.job.enums.JobCategory;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 공고 제목과 부서 이름으로 직무를 고른다. 회사마다 제목 모양이 달라 실제 공고로 규칙을 맞췄다.
 * 팀 이름보다 직무 이름을 믿는다. "[AI Frontier Div.] Senior Product Designer"는 데이터·AI가 아니라 디자인이다.
 */
@Component
public class JobCategoryClassifier {

    private static final Pattern BRACKETS = Pattern.compile("\\[[^\\]]*\\]");
    private static final Pattern PARENTHESES = Pattern.compile("\\([^)]*\\)");
    private static final String TEAM_SEPARATOR = " - ";

    // 10개 직무에 들어가지 않는 일(물류·시설, 하드웨어·임베디드, 통번역)과 실제 공고가 아닌 인재풀
    private static final Pattern EXCLUDED = ignoreCase("물류|배송|배달|설비|시설|건설|안전|보건|공정 ?관리|서브허브|캠프|입고|출고"
            + "|물리보안|손실방지|통번역|통역|대규모 채용|채용관심등록|인재풀"
            + "|hardware|mechanical|electrical|silicon|firmware|kernel|compiler|device driver|\\b(rack|chip|soc|npu)\\b"
            + "|fulfillment|logistics|warehouse|facilit|maintenance|loss prevention"
            + "|expression of interest|talent (pool|network)");

    // 위에 있는 규칙이 먼저다. 직무 이름이 뚜렷한 것부터 놓고, 팀 이름에도 자주 나오는 말(보안, 데이터)은 뒤에 둔다
    private static final List<Rule> RULES = List.of(
            new Rule(
                    JobCategory.DATA_AI,
                    "\\b(data|machine learning|ml|ai|llm|deep learning)\\b[^,]*\\b(engineer|scientist|analyst|researcher)"
                            + "|데이터 ?(엔지니어|분석가|사이언티스트)|머신러닝|(research|applied) (engineer|scientist)"
                            + "|business analyst|비즈니스 분석가"),
            new Rule(JobCategory.BACKEND, "back-?end|백엔드|서버 ?(개발|엔지니어)|server (engineer|developer)"),
            new Rule(JobCategory.FRONTEND, "front-?end|프론트엔드|\\bweb (engineer|developer)|웹 ?개발"),
            new Rule(
                    JobCategory.MOBILE, "\\b(ios|android)\\b|안드로이드|mobile (engineer|developer)|모바일 ?(개발|엔지니어)|flutter"),
            new Rule(JobCategory.DESIGN, "\\b(designer|artist|art director|technical art|ux)\\b|디자이너|디자인"),
            new Rule(
                    JobCategory.MARKETING,
                    "\\bmarket(ing|er)\\b|마케팅|마케터|\\bbrand (marketing|manager)|브랜딩"
                            + "|\\bcontent (manager|producer|creator)|콘텐츠|\\b(pr|crm) manager|communications"),
            new Rule(
                    JobCategory.SALES,
                    "\\bsales\\b|영업|세일즈|account (manager|executive|management)|business development|사업 ?개발"
                            + "|partnership|제휴|customer success|solutions? (engineer|architect|consultant)"),
            new Rule(
                    JobCategory.PRODUCT,
                    "\\bproduct (manager|owner|management|builder|lead)|\\b(pm|po|tpm)\\b"
                            + "|(program|project) manage(r|ment)|프로덕트 ?(매니저|오너)|기획"),
            new Rule(
                    JobCategory.MANAGEMENT,
                    "financ|account(ing|ant)|회계|재무|세무|공시|자금|\\btax\\b|treasury|\\blegal\\b|counsel|법무|변호사|노무"
                            + "|\\b(hr|hrbp|er manager|ir)\\b|recruit|인사|compliance|컴플라이언스|\\baudit|감사|총무"
                            + "|general affairs|procurement|구매|payroll|executive assistant"),
            new Rule(
                    JobCategory.INFRA_SECURITY,
                    "\\b(sre|dba)\\b|site reliability|devops|devsecops|infrastructure|인프라|cloud|클라우드|network|네트워크"
                            + "|security|보안|취약점|위협 대응|(platform|systems?|\\bit) engineer|시스템 ?엔지니어|database"),
            new Rule(JobCategory.DATA_AI, "\\b(data|machine learning|ml|ai|llm)\\b|데이터|analytics"));

    // 분야를 적지 않은 개발자 공고는 백엔드로 본다
    private static final Pattern GENERAL_DEVELOPER =
            ignoreCase("software (development )?engineer|소프트웨어 ?(개발|엔지니어)|full[- ]?stack|풀스택|developer|개발자");

    /**
     * 직무를 알 수 없으면 빈 값을 돌려준다. 제목의 직무 부분, 팀 이름까지 넣은 제목, 부서 이름 순으로 본다.
     */
    public Optional<JobCategory> classify(String title, List<String> departments) {
        String fullTitle = BRACKETS.matcher(title).replaceAll(" ").strip();
        String roleName = PARENTHESES.matcher(fullTitle).replaceAll(" ").split(TEAM_SEPARATOR, 2)[0];
        if (EXCLUDED.matcher(roleName).find()) {
            return Optional.empty();
        }
        return findByRules(roleName)
                .or(() -> findByRules(fullTitle))
                .or(() -> findGeneralDeveloper(fullTitle))
                .or(() -> findByRules(String.join(" ", departments)));
    }

    private static Optional<JobCategory> findByRules(String text) {
        return RULES.stream()
                .filter(rule -> rule.pattern().matcher(text).find())
                .map(Rule::category)
                .findFirst();
    }

    private static Optional<JobCategory> findGeneralDeveloper(String title) {
        return GENERAL_DEVELOPER.matcher(title).find() ? Optional.of(JobCategory.BACKEND) : Optional.empty();
    }

    private static Pattern ignoreCase(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    }

    private record Rule(JobCategory category, Pattern pattern) {

        Rule(JobCategory category, String regex) {
            this(category, ignoreCase(regex));
        }
    }
}
